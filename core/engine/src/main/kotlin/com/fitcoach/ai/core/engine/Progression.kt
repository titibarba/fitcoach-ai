package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.MovementPattern
import kotlin.math.floor
import kotlin.math.max

/** Résultat d'une série réalisée. */
data class SetResult(val reps: Int, val weightKg: Double?, val rpe: Int?, val completed: Boolean = true)

/** Ce que l'utilisateur a signalé pendant l'exercice. */
data class SessionFlags(
    val painReported: Boolean = false,
    val techniqueDoubt: Boolean = false,
)

enum class ProgressionAction {
    INCREASE_LOAD, INCREASE_REPS, HOLD, REDUCE_LOAD, SUGGEST_HARDER_VARIANT, SUGGEST_EASIER_VARIANT,
}

data class ProgressionDecision(
    val action: ProgressionAction,
    val nextWeightKg: Double?,
    val nextRepsTarget: Int?,
    /** Explication en français, affichée à l'utilisateur. */
    val reason: String,
)

/**
 * Progression « double » : d'abord les répétitions jusqu'au haut de la plage, puis la charge.
 * Règle de sécurité absolue : aucune augmentation en cas de douleur, de doute technique,
 * de récupération insuffisante ou d'effort perçu maximal.
 */
object ProgressionEngine {

    fun decide(
        exercise: Exercise,
        repsMin: Int,
        repsMax: Int,
        lastSession: List<SetResult>,
        flags: SessionFlags = SessionFlags(),
        readiness: Readiness = Readiness.GOOD,
        consecutiveMisses: Int = 0,
    ): ProgressionDecision {
        val weight = lastSession.mapNotNull { it.weightKg }.maxOrNull()?.takeIf { it > 0 }
        if (lastSession.isEmpty()) {
            val advice = if (exercise.equipment.isEmpty()) {
                "Première séance : visez $repsMin à $repsMax répétitions avec une technique propre, sans aller à l'échec."
            } else {
                "Première séance : choisissez une charge confortable pour $repsMin à $repsMax répétitions."
            }
            return ProgressionDecision(ProgressionAction.HOLD, weight, repsMin, advice)
        }
        if (flags.painReported) {
            return ProgressionDecision(
                ProgressionAction.SUGGEST_EASIER_VARIANT, weight?.let { roundDown(it * 0.8, exercise) }, repsMin,
                "Douleur signalée : pas d'augmentation. Utilisez la variante simplifiée ou une charge réduite, " +
                    "et consultez un professionnel de la santé si la douleur persiste.",
            )
        }
        if (readiness == Readiness.STOP) {
            return ProgressionDecision(ProgressionAction.HOLD, weight, repsMin, "Entraînement suspendu en raison des symptômes signalés.")
        }
        if (readiness == Readiness.POOR) {
            return ProgressionDecision(ProgressionAction.REDUCE_LOAD, weight?.let { roundDown(it * 0.9, exercise) }, repsMin,
                "Récupération insuffisante : charge réduite d'environ 10 % aujourd'hui.")
        }
        if (flags.techniqueDoubt) {
            return ProgressionDecision(ProgressionAction.HOLD, weight, repsMin, "Technique à consolider : même charge, priorité à l'exécution.")
        }

        val done = lastSession.filter { it.completed }
        val allSetsComplete = done.size == lastSession.size && done.all { it.reps >= repsMin }
        val allAtTop = allSetsComplete && done.all { it.reps >= repsMax }
        val rpes = done.mapNotNull { it.rpe }
        val maxRpe = rpes.maxOrNull()
        val effortOk = maxRpe == null || maxRpe <= 8

        if (!allSetsComplete) {
            return if (consecutiveMisses + 1 >= 2 && weight != null) {
                ProgressionDecision(ProgressionAction.REDUCE_LOAD, roundDown(weight * 0.9, exercise), repsMin,
                    "Objectif manqué deux séances de suite : charge réduite d'environ 10 % pour repartir sur de bonnes bases.")
            } else {
                ProgressionDecision(ProgressionAction.HOLD, weight, repsMin, "Objectif pas encore atteint : même charge la prochaine fois.")
            }
        }
        if (maxRpe != null && maxRpe >= 10 || readiness == Readiness.MODERATE) {
            return ProgressionDecision(ProgressionAction.HOLD, weight, repsMax,
                if (readiness == Readiness.MODERATE) "Fatigue modérée : on consolide avant d'augmenter."
                else "Effort maximal atteint : on consolide avant d'augmenter.")
        }
        if (allAtTop && effortOk) {
            return if (weight != null) {
                val next = increase(weight, exercise)
                ProgressionDecision(ProgressionAction.INCREASE_LOAD, next, repsMin,
                    "Toutes les séries au maximum de la plage avec un effort maîtrisé : passez à ${formatKg(next)} kg et visez $repsMin répétitions.")
            } else if (exercise.harderVariant != null) {
                ProgressionDecision(ProgressionAction.SUGGEST_HARDER_VARIANT, null, repsMin,
                    "Plage de répétitions maîtrisée au poids du corps : essayez la variante plus difficile.")
            } else {
                ProgressionDecision(ProgressionAction.INCREASE_REPS, null, repsMax + 2, "Plage maîtrisée : ajoutez 2 répétitions par série.")
            }
        }
        // Dans la plage : viser une répétition de plus par série, même charge.
        val target = (done.minOf { it.reps } + 1).coerceAtMost(repsMax)
        return ProgressionDecision(ProgressionAction.INCREASE_REPS, weight, target,
            "Même charge ; visez $target répétitions par série la prochaine fois.")
    }

    /** Incrément : ~5 % pour les grands mouvements du bas du corps, ~2,5 % sinon, arrondi au matériel. */
    fun increase(weight: Double, exercise: Exercise): Double {
        val lower = exercise.pattern in setOf(MovementPattern.SQUAT, MovementPattern.HINGE, MovementPattern.LUNGE)
        val step = step(exercise)
        val raw = weight * if (lower) 1.05 else 1.025
        val rounded = floor(raw / step) * step
        return max(rounded, weight + step)
    }

    private fun roundDown(weight: Double, exercise: Exercise): Double {
        val step = step(exercise)
        return max(step, floor(weight / step) * step)
    }

    fun step(exercise: Exercise): Double = when {
        Equipment.BARBELL in exercise.equipment -> 2.5
        Equipment.KETTLEBELL in exercise.equipment -> 4.0
        Equipment.MACHINES in exercise.equipment -> 2.5
        Equipment.DUMBBELLS in exercise.equipment -> 1.0
        else -> 1.0
    }

    /** Progression cardio : au plus +10 % de durée par semaine, seulement si la séance a été facile. */
    fun nextCardioMinutes(previousMinutes: Int, completed: Boolean, rpe: Int?, readiness: Readiness): Int = when {
        readiness == Readiness.STOP -> 0
        readiness == Readiness.POOR -> (previousMinutes * 0.7).toInt().coerceAtLeast(10)
        !completed || (rpe != null && rpe >= 8) -> previousMinutes
        readiness == Readiness.MODERATE -> previousMinutes
        else -> previousMinutes + max(1, previousMinutes / 10)
    }

    private fun formatKg(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString().replace('.', ',')
}
