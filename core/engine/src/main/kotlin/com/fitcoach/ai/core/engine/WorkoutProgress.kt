package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.Measurement
import kotlin.math.roundToInt

/** Série enregistrée pendant une séance (réalisée ou passée). */
data class LoggedSet(
    val exerciseOrder: Int,
    val exerciseId: String,
    val setNumber: Int,
    val reps: Int?,
    val weightKg: Double?,
    val durationSec: Int?,
    val rpe: Int?,
    val completed: Boolean,
    val skipped: Boolean,
    val painReported: Boolean = false,
    val techniqueDoubt: Boolean = false,
)

/** Position courante : exercice [exerciseIndex], série [setNumber] (à partir de 1). */
data class WorkoutPosition(val exerciseIndex: Int, val setNumber: Int)

/**
 * Logique pure de la séance en cours. La position n'est pas stockée : elle se déduit des séries
 * enregistrées, ce qui rend la reprise après une fermeture de l'application exacte par construction.
 */
object WorkoutProgress {

    /** Premier exercice dont toutes les séries ne sont pas encore enregistrées ; null = séance terminée. */
    fun position(prescription: SessionPrescription, logged: List<LoggedSet>): WorkoutPosition? {
        prescription.exercises.forEachIndexed { index, exercise ->
            val done = logged.count { it.exerciseOrder == index }
            if (done < exercise.sets) return WorkoutPosition(index, done + 1)
        }
        return null
    }

    /** Progression globale 0..1 en séries. */
    fun fraction(prescription: SessionPrescription, logged: List<LoggedSet>): Float {
        val total = prescription.exercises.sumOf { it.sets }
        if (total == 0) return 1f
        val done = prescription.exercises.indices.sumOf { i -> minOf(logged.count { it.exerciseOrder == i }, prescription.exercises[i].sets) }
        return done.toFloat() / total
    }

    /** Temps actif (pauses exclues). */
    fun activeSeconds(accumulatedSec: Int, activeSinceMs: Long?, nowMs: Long): Int =
        accumulatedSec + (activeSinceMs?.let { ((nowMs - it).coerceAtLeast(0) / 1000).toInt() } ?: 0)

    /** Repos restant en secondes (0 si aucun repos en cours). */
    fun restRemaining(restEndsAtMs: Long?, nowMs: Long): Int =
        restEndsAtMs?.let { (((it - nowMs).coerceAtLeast(0) + 999) / 1000).toInt() } ?: 0

    /** Volume de musculation (répétitions × charge) des séries réalisées. */
    fun volumeKg(logged: List<LoggedSet>): Double =
        logged.filter { it.completed && !it.skipped }.sumOf { (it.reps ?: 0) * (it.weightKg ?: 0.0) }
}

enum class RecordType { MAX_WEIGHT, MAX_REPS, ESTIMATED_1RM, LONGEST_DURATION }

data class RecordCandidate(val exerciseId: String, val type: RecordType, val value: Double)

object PersonalRecords {

    /** Formule d'Epley, fiable jusqu'à environ 12 répétitions. */
    fun estimatedOneRepMax(weightKg: Double, reps: Int): Double =
        if (reps <= 1) weightKg else weightKg * (1 + reps / 30.0)

    /** Meilleures valeurs d'une séance pour un exercice (séries réalisées sans douleur). */
    fun candidates(exercise: Exercise, sets: List<LoggedSet>): List<RecordCandidate> {
        val valid = sets.filter { it.exerciseId == exercise.id && it.completed && !it.skipped && !it.painReported }
        if (valid.isEmpty()) return emptyList()
        return buildList {
            if (exercise.measurement == Measurement.DURATION) {
                valid.mapNotNull { it.durationSec }.maxOrNull()?.let { add(RecordCandidate(exercise.id, RecordType.LONGEST_DURATION, it.toDouble())) }
                return@buildList
            }
            val weighted = valid.filter { (it.weightKg ?: 0.0) > 0 && (it.reps ?: 0) > 0 }
            if (weighted.isNotEmpty()) {
                add(RecordCandidate(exercise.id, RecordType.MAX_WEIGHT, weighted.maxOf { it.weightKg!! }))
                val best = weighted.filter { it.reps!! <= 12 }.maxOfOrNull { estimatedOneRepMax(it.weightKg!!, it.reps!!) }
                best?.let { add(RecordCandidate(exercise.id, RecordType.ESTIMATED_1RM, (it * 10).roundToInt() / 10.0)) }
            } else {
                valid.mapNotNull { it.reps }.maxOrNull()?.let { add(RecordCandidate(exercise.id, RecordType.MAX_REPS, it.toDouble())) }
            }
        }
    }
}
