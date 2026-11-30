package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.ExerciseCategory
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.FitnessLevel
import com.fitcoach.ai.core.model.Measurement
import com.fitcoach.ai.core.model.MovementPattern
import com.fitcoach.ai.core.model.MovementPattern.CARRY
import com.fitcoach.ai.core.model.MovementPattern.CORE
import com.fitcoach.ai.core.model.MovementPattern.FULL_BODY
import com.fitcoach.ai.core.model.MovementPattern.HINGE
import com.fitcoach.ai.core.model.MovementPattern.HORIZONTAL_PULL
import com.fitcoach.ai.core.model.MovementPattern.HORIZONTAL_PUSH
import com.fitcoach.ai.core.model.MovementPattern.ISOLATION_LOWER
import com.fitcoach.ai.core.model.MovementPattern.ISOLATION_UPPER
import com.fitcoach.ai.core.model.MovementPattern.LUNGE
import com.fitcoach.ai.core.model.MovementPattern.SQUAT
import com.fitcoach.ai.core.model.MovementPattern.VERTICAL_PULL
import com.fitcoach.ai.core.model.MovementPattern.VERTICAL_PUSH
import com.fitcoach.ai.core.model.MuscleGroup
import com.fitcoach.ai.core.model.SportActivity
import com.fitcoach.ai.core.model.UserProfile
import kotlin.math.roundToInt

/** Phase du bloc : semaines de travail ou semaine allégée (récupération). */
enum class WeekPhase { BUILD, DELOAD }

/** Construit une séance complète (échauffement, corps, retour au calme) qui tient dans [minutes]. */
class SessionBuilder(catalog: List<Exercise>, private val profile: UserProfile) {

    private val selector = ExerciseSelector(catalog, profile)
    private val level = profile.fitnessLevel

    private data class Slot(val patterns: List<MovementPattern>, val muscles: Set<MuscleGroup> = emptySet())

    private val fullBody = listOf(
        Slot(listOf(SQUAT, LUNGE)),
        Slot(listOf(HORIZONTAL_PUSH, VERTICAL_PUSH)),
        Slot(listOf(HINGE)),
        Slot(listOf(HORIZONTAL_PULL, VERTICAL_PULL)),
        Slot(listOf(CORE)),
        Slot(listOf(LUNGE, SQUAT)),
        Slot(listOf(VERTICAL_PUSH, HORIZONTAL_PUSH)),
        Slot(listOf(CARRY, FULL_BODY)),
    )
    private val upper = listOf(
        Slot(listOf(HORIZONTAL_PUSH)),
        Slot(listOf(HORIZONTAL_PULL)),
        Slot(listOf(VERTICAL_PUSH)),
        Slot(listOf(VERTICAL_PULL, HORIZONTAL_PULL)),
        Slot(listOf(ISOLATION_UPPER), setOf(MuscleGroup.BICEPS)),
        Slot(listOf(ISOLATION_UPPER, VERTICAL_PUSH), setOf(MuscleGroup.TRICEPS)),
        Slot(listOf(CORE)),
    )
    private val lower = listOf(
        Slot(listOf(SQUAT)),
        Slot(listOf(HINGE)),
        Slot(listOf(LUNGE)),
        Slot(listOf(ISOLATION_LOWER, HINGE), setOf(MuscleGroup.GLUTES, MuscleGroup.HIP_ABDUCTORS)),
        Slot(listOf(ISOLATION_LOWER), setOf(MuscleGroup.CALVES)),
        Slot(listOf(CORE)),
    )

    fun build(focus: SessionFocus, minutes: Int, seed: Int = 0, phase: WeekPhase = WeekPhase.BUILD): SessionPrescription {
        require(minutes in 10..120) { "Durée hors limites : $minutes" }
        val session = when (focus) {
            SessionFocus.FULL_BODY -> strength(focus, fullBody, minutes, seed, phase)
            SessionFocus.UPPER_BODY -> strength(focus, upper, minutes, seed, phase)
            SessionFocus.LOWER_BODY -> strength(focus, lower, minutes, seed, phase)
            SessionFocus.CARDIO_ENDURANCE -> cardioEndurance(minutes, seed, phase)
            SessionFocus.CARDIO_INTERVALS -> cardioIntervals(minutes, seed, phase)
            SessionFocus.MOBILITY -> mobility(minutes, seed)
        }
        return session.copy(isDeload = phase == WeekPhase.DELOAD)
    }

    // ---------- Échauffement et retour au calme ----------

    private fun warmUpSeconds(minutes: Int) = when {
        minutes <= 15 -> 120
        minutes <= 30 -> 240
        else -> 300
    }

    private fun warmUp(minutes: Int): PrescribedExercise? {
        val ex = selector.byId("dynamic_warm_up") ?: return null
        return PrescribedExercise(ex.id, ex.nameFr, SessionBlock.WARM_UP, sets = 1, durationSec = warmUpSeconds(minutes), restSec = 0)
    }

    private fun coolDownCount(minutes: Int) = when {
        minutes <= 15 -> 1
        minutes <= 30 -> 2
        else -> 3
    }

    /** Temps réservé au retour au calme (étirements de 30 s, souvent par côté, + transition). */
    private fun coolDownReserve(minutes: Int) = coolDownCount(minutes) * 90

    private fun coolDown(worked: Set<MuscleGroup>, minutes: Int, exclude: Set<String>): List<PrescribedExercise> {
        val count = coolDownCount(minutes)
        val stretches = selector.allowed.filter { it.pattern == MovementPattern.STRETCH && it.id !in exclude }
        val targeted = stretches.filter { it.primaryMuscle in worked }.sortedBy { it.id }
        val chosen = (targeted + stretches.sortedBy { it.id }).distinct().take(count)
        return chosen.map { e ->
            PrescribedExercise(
                e.id, e.nameFr, SessionBlock.COOL_DOWN, sets = 1,
                durationSec = e.durationMinSec ?: 30, restSec = 0, perSide = e.perSide,
            )
        }
    }

    // ---------- Musculation ----------

    private fun mainGoal(): FitnessGoalType =
        profile.goals.firstOrNull { it in setOf(FitnessGoalType.STRENGTH, FitnessGoalType.MUSCLE_GAIN, FitnessGoalType.ENDURANCE, FitnessGoalType.FAT_LOSS, FitnessGoalType.CARDIO_CAPACITY) }
            ?: profile.primaryGoal

    private fun baseSets(): Int = when (level) {
        FitnessLevel.BEGINNER -> 2
        FitnessLevel.INTERMEDIATE -> 3
        FitnessLevel.ADVANCED -> 4
    }

    private fun targetRpe(phase: WeekPhase): Int = when {
        phase == WeekPhase.DELOAD -> 6
        level == FitnessLevel.BEGINNER -> 7
        else -> 8
    }

    /** Séries, répétitions et repos selon l'objectif principal ; le poids du corps garde la plage du catalogue. */
    private fun dose(e: Exercise, block: SessionBlock, phase: WeekPhase, shortSession: Boolean): PrescribedExercise {
        val isolationOrCore = e.pattern in setOf(ISOLATION_UPPER, ISOLATION_LOWER, CORE, CARRY) || e.category == ExerciseCategory.CORE
        var sets = if (isolationOrCore) minOf(baseSets(), e.sets) else baseSets()
        var repsMin = e.repsMin
        var repsMax = e.repsMax
        var rest = e.restSec
        val loaded = e.equipment.isNotEmpty() && e.measurement == Measurement.REPS && !isolationOrCore
        if (loaded) {
            when (mainGoal()) {
                FitnessGoalType.STRENGTH -> if (level == FitnessLevel.BEGINNER) { repsMin = 8; repsMax = 10; rest = 120 } else { repsMin = 4; repsMax = 6; rest = 150 }
                FitnessGoalType.MUSCLE_GAIN -> { repsMin = 8; repsMax = 12; rest = 90 }
                FitnessGoalType.ENDURANCE, FitnessGoalType.FAT_LOSS, FitnessGoalType.CARDIO_CAPACITY -> { repsMin = 12; repsMax = 15; rest = 60 }
                else -> Unit
            }
        }
        if (phase == WeekPhase.DELOAD) sets = (sets - 1).coerceAtLeast(1)
        if (shortSession) rest = (rest * 0.67).roundToInt().coerceAtLeast(30)
        val duration = when (e.measurement) {
            Measurement.DURATION -> when (level) {
                FitnessLevel.BEGINNER -> e.durationMinSec
                FitnessLevel.INTERMEDIATE -> ((e.durationMinSec ?: 30) + (e.durationMaxSec ?: 30)) / 2
                FitnessLevel.ADVANCED -> e.durationMaxSec
            }
            Measurement.REPS -> null
        }
        return PrescribedExercise(
            exerciseId = e.id, nameFr = e.nameFr, block = block, sets = sets,
            repsMin = if (duration == null) repsMin else null,
            repsMax = if (duration == null) repsMax else null,
            durationSec = duration, restSec = rest, perSide = e.perSide, targetRpe = targetRpe(phase),
        )
    }

    private fun strength(focus: SessionFocus, slots: List<Slot>, minutes: Int, seed: Int, phase: WeekPhase): SessionPrescription {
        val budget = minutes * 60
        val short = minutes <= 20
        val warm = warmUp(minutes)
        val used = mutableSetOf<String>()
        warm?.let { used += it.exerciseId }
        val reservedCoolDown = coolDownReserve(minutes)
        var remaining = budget - (warm?.estimatedSeconds() ?: 0) - reservedCoolDown

        val main = mutableListOf<PrescribedExercise>()
        val worked = mutableSetOf<MuscleGroup>()
        slots.forEachIndexed { i, slot ->
            val e = selector.pick(slot.patterns, used, seed + i, slot.muscles) ?: return@forEachIndexed
            val p = dose(e, SessionBlock.MAIN, phase, short)
            if (p.estimatedSeconds() <= remaining || main.size < 2) {
                main += p; used += e.id; remaining -= p.estimatedSeconds()
                worked += e.primaryMuscle; worked += e.secondaryMuscles
            }
        }
        // Peu d'exercices compatibles (limitations, matériel) : compléter avec d'autres mouvements
        // du même type de séance, puis par des séries supplémentaires (5 au maximum).
        val pool = slots.flatMap { it.patterns }.distinct()
        var filler = 0
        // La semaine allégée reste volontairement plus courte : pas de complément.
        while (remaining > 0 && phase == WeekPhase.BUILD) {
            val e = selector.pick(pool, used, seed + filler++) ?: break
            val p = dose(e, SessionBlock.MAIN, phase, short)
            if (p.estimatedSeconds() > remaining) break
            main += p; used += e.id; remaining -= p.estimatedSeconds()
            worked += e.primaryMuscle; worked += e.secondaryMuscles
        }
        var grew = phase == WeekPhase.BUILD
        while (grew) {
            grew = false
            for (i in main.indices) {
                val bigger = main[i].copy(sets = main[i].sets + 1)
                val extra = bigger.estimatedSeconds() - main[i].estimatedSeconds()
                if (main[i].sets < 5 && extra <= remaining) { main[i] = bigger; remaining -= extra; grew = true }
            }
        }
        // Trop long malgré tout (séance très courte) : réduire les séries, jamais sous 1.
        while (main.sumOf { it.estimatedSeconds() } > budget - (warm?.estimatedSeconds() ?: 0) - reservedCoolDown) {
            val idx = main.indices.maxByOrNull { main[it].sets } ?: break
            if (main[idx].sets <= 1) break
            main[idx] = main[idx].copy(sets = main[idx].sets - 1)
        }
        var cool = coolDown(worked, minutes, used)
        // Vérification finale de la durée totale.
        val fixed = listOfNotNull(warm).sumOf { it.estimatedSeconds() }
        while (fixed + main.sumOf { it.estimatedSeconds() } + cool.sumOf { it.estimatedSeconds() } > budget) {
            val idx = main.indices.filter { main[it].sets > 1 }.maxByOrNull { main[it].sets }
            when {
                idx != null -> main[idx] = main[idx].copy(sets = main[idx].sets - 1)
                cool.size > 1 -> cool = cool.dropLast(1)
                main.size > 2 -> main.removeAt(main.lastIndex)
                else -> break
            }
        }
        val title = when (focus) {
            SessionFocus.UPPER_BODY -> "Haut du corps"
            SessionFocus.LOWER_BODY -> "Bas du corps"
            else -> "Corps entier"
        }
        val notes = buildList {
            add("Choisissez une charge qui laisse 2 à 3 répétitions en réserve (effort perçu ${targetRpe(phase)}/10).")
            if (phase == WeekPhase.DELOAD) add("Semaine allégée : moins de séries pour récupérer et progresser ensuite.")
        }
        return SessionPrescription(focus, title, minutes, if (phase == WeekPhase.DELOAD) Intensity.LOW else Intensity.MODERATE,
            listOfNotNull(warm) + main + cool, notes)
    }

    // ---------- Cardio ----------

    private val activityToCardio = mapOf(
        SportActivity.RUNNING to listOf("easy_run", "treadmill_run"),
        SportActivity.CYCLING to listOf("outdoor_ride_endurance", "stationary_bike_endurance"),
        SportActivity.WALKING to listOf("brisk_walk", "incline_treadmill_walk"),
        SportActivity.HIKING to listOf("brisk_walk", "incline_treadmill_walk"),
    )

    private fun steadyCandidates(): List<Exercise> {
        val all = selector.allowed.filter { it.pattern == MovementPattern.CARDIO_STEADY && it.id != "recovery_walk" }
        val liked = profile.activities.flatMap { activityToCardio[it].orEmpty() }.toSet()
        return all.sortedWith(
            compareBy<Exercise> { if (it.id in liked) 0 else 1 }
                .thenBy { if (it.equipment.isNotEmpty()) 0 else 1 }
                // Un débutant qui ne court pas commence par la marche plutôt que par la course continue.
                .thenBy { if (level == FitnessLevel.BEGINNER && it.id in setOf("easy_run", "treadmill_run") && it.id !in liked) 1 else 0 }
                .thenBy { it.id },
        )
    }

    private fun cardioEndurance(minutes: Int, seed: Int, phase: WeekPhase): SessionPrescription {
        val candidates = steadyCandidates()
        val top = candidates.take(2).ifEmpty { candidates }
        val e = top.getOrNull(Math.floorMod(seed, top.size.coerceAtLeast(1)))
        val coolSec = if (minutes <= 20) 60 else 120
        val mainSec = (minutes * 60 - coolSec - PrescribedExercise.TRANSITION_SEC * 2).let { if (phase == WeekPhase.DELOAD) (it * 0.8).toInt() else it }
        val main = e?.let {
            PrescribedExercise(it.id, it.nameFr, SessionBlock.MAIN, sets = 1, durationSec = (mainSec / 60) * 60, restSec = 0,
                targetRpe = if (phase == WeekPhase.DELOAD) 4 else 5,
                note = "Allure conversationnelle : vous pouvez parler en phrases complètes.")
        }
        val cool = coolDown(setOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES, MuscleGroup.HIP_FLEXORS), minOf(minutes, 20), emptySet()).take(if (minutes <= 20) 1 else 2)
        return SessionPrescription(SessionFocus.CARDIO_ENDURANCE, "Endurance fondamentale", minutes, Intensity.LOW,
            listOfNotNull(main) + cool,
            listOf("L'échauffement est inclus : commencez les 5 premières minutes très doucement."))
    }

    private fun cardioIntervals(minutes: Int, seed: Int, phase: WeekPhase): SessionPrescription {
        val hard = selector.highIntensityAllowed()
        val preferred = if (hard) listOf("run_intervals", "stationary_bike_intervals", "rower_intervals", "jump_rope", "stair_climb")
        else listOf("run_walk_intervals", "stationary_bike_intervals", "stair_climb", "step_jacks", "shadow_boxing")
        val options = preferred.mapNotNull { selector.byId(it) }
            .ifEmpty { selector.allowed.filter { it.pattern == MovementPattern.CARDIO_INTERVAL && (hard || it.difficulty == 1) } }
        if (options.isEmpty()) return cardioEndurance(minutes, seed, phase)
        val e = options[Math.floorMod(seed, minOf(2, options.size))]
        val warm = warmUp(minutes)
        val work = e.durationMinSec ?: 60
        val rest = e.restSec.coerceAtLeast(30)
        val available = minutes * 60 - (warm?.estimatedSeconds() ?: 0) - 120
        var sets = ((available + rest) / (work + rest)).coerceIn(3, e.sets * 2)
        if (phase == WeekPhase.DELOAD) sets = (sets * 0.7).toInt().coerceAtLeast(3)
        val main = PrescribedExercise(e.id, e.nameFr, SessionBlock.MAIN, sets = sets, durationSec = work, restSec = rest,
            targetRpe = if (hard) 8 else 6,
            note = if (hard) "Effort soutenu mais contrôlé ; la dernière répétition doit ressembler à la première."
            else "Effort modéré : essoufflé mais capable de dire quelques mots.")
        val cool = coolDown(setOf(MuscleGroup.QUADS, MuscleGroup.CALVES, MuscleGroup.HAMSTRINGS), minutes, setOf(e.id)).take(2)
        // Le nombre d'intervalles est plafonné par sécurité : le temps restant devient de l'endurance facile.
        val left = minutes * 60 - listOfNotNull(warm, main).sumOf { it.estimatedSeconds() } - cool.sumOf { it.estimatedSeconds() }
        val steady = steadyCandidates().firstOrNull()?.takeIf { left >= 6 * 60 && phase == WeekPhase.BUILD }?.let {
            PrescribedExercise(it.id, it.nameFr, SessionBlock.CONDITIONING, sets = 1,
                durationSec = ((left - PrescribedExercise.TRANSITION_SEC) / 60) * 60, restSec = 0, targetRpe = 4,
                note = "Retour progressif au calme, allure très facile.")
        }
        return SessionPrescription(SessionFocus.CARDIO_INTERVALS, "Intervalles", minutes, if (hard) Intensity.HIGH else Intensity.MODERATE,
            listOfNotNull(warm, main, steady) + cool,
            listOf("Récupération active entre les répétitions (marche ou pédalage léger)."))
    }

    // ---------- Mobilité ----------

    private fun mobility(minutes: Int, seed: Int): SessionPrescription {
        val wantsPosture = FitnessGoalType.POSTURE in profile.goals
        val groups = buildList {
            add(listOf("cat_cow", "thoracic_rotation"))
            add(listOf("worlds_greatest_stretch", "hip_flexor_stretch", "hip_90_90"))
            add(listOf("wall_slides", "band_shoulder_dislocate", "doorway_chest_stretch", "arm_circles"))
            add(listOf("bird_dog", "dead_bug"))
            if (wantsPosture) add(listOf("chin_tuck", "prone_ytw", "band_face_pull"))
            add(listOf("hamstring_stretch", "downward_dog"))
            add(listOf("pigeon_stretch", "seated_figure_four", "butterfly_stretch"))
            add(listOf("calf_stretch", "ankle_circles", "single_leg_balance"))
            add(listOf("child_pose", "supine_twist", "knees_to_chest"))
        }
        val warm = selector.byId("dynamic_warm_up")?.let {
            PrescribedExercise(it.id, it.nameFr, SessionBlock.WARM_UP, sets = 1, durationSec = 120, restSec = 0)
        }
        val breathing = selector.byId("diaphragmatic_breathing")?.let {
            PrescribedExercise(it.id, it.nameFr, SessionBlock.COOL_DOWN, sets = 1, durationSec = if (minutes <= 20) 120 else 180, restSec = 0)
        }
        val budget = minutes * 60 - (warm?.estimatedSeconds() ?: 0) - (breathing?.estimatedSeconds() ?: 0)
        val chosen = mutableListOf<PrescribedExercise>()
        var used = 0
        fun prescribe(e: Exercise) = if (e.measurement == Measurement.DURATION) {
            PrescribedExercise(e.id, e.nameFr, SessionBlock.MAIN, sets = e.sets.coerceAtMost(2), durationSec = e.durationMinSec, restSec = 15, perSide = e.perSide)
        } else {
            PrescribedExercise(e.id, e.nameFr, SessionBlock.MAIN, sets = e.sets.coerceAtMost(2), repsMin = e.repsMin, repsMax = e.repsMax, restSec = 15, perSide = e.perSide)
        }
        groups.forEachIndexed { i, ids ->
            val options = ids.mapNotNull { selector.byId(it) }
            if (options.isEmpty()) return@forEachIndexed
            val e = options[Math.floorMod(seed + i, options.size)]
            val p = prescribe(e)
            if (used + p.estimatedSeconds() <= budget) { chosen += p; used += p.estimatedSeconds() }
            else if (chosen.size < 2) {
                val single = p.copy(sets = 1)
                if (used + single.estimatedSeconds() <= budget) { chosen += single; used += single.estimatedSeconds() }
            }
        }
        // Séance plus longue : autres mouvements des mêmes régions, puis une série de plus.
        groups.flatten().mapNotNull { selector.byId(it) }.filter { e -> chosen.none { it.exerciseId == e.id } }.forEach { e ->
            val p = prescribe(e)
            if (used + p.estimatedSeconds() <= budget) { chosen += p; used += p.estimatedSeconds() }
        }
        for (i in chosen.indices) {
            val bigger = chosen[i].copy(sets = chosen[i].sets + 1)
            val extra = bigger.estimatedSeconds() - chosen[i].estimatedSeconds()
            if (chosen[i].sets < 3 && used + extra <= budget) { chosen[i] = bigger; used += extra }
        }
        return SessionPrescription(SessionFocus.MOBILITY, "Mobilité et récupération active", minutes, Intensity.LOW,
            listOfNotNull(warm) + chosen + listOfNotNull(breathing),
            listOf("Amplitude confortable, sans douleur. Respirez lentement."))
    }
}
