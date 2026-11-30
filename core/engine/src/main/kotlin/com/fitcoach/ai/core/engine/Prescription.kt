package com.fitcoach.ai.core.engine

import kotlinx.serialization.Serializable

@Serializable
enum class SessionFocus { FULL_BODY, UPPER_BODY, LOWER_BODY, CARDIO_ENDURANCE, CARDIO_INTERVALS, MOBILITY }

@Serializable
enum class SessionBlock { WARM_UP, MAIN, CONDITIONING, COOL_DOWN }

@Serializable
enum class Intensity { LOW, MODERATE, HIGH }

/** Un exercice prescrit dans une séance. Durées en secondes. */
@Serializable
data class PrescribedExercise(
    val exerciseId: String,
    val nameFr: String,
    val block: SessionBlock,
    val sets: Int,
    val repsMin: Int? = null,
    val repsMax: Int? = null,
    val durationSec: Int? = null,
    val restSec: Int,
    val perSide: Boolean = false,
    /** Effort perçu visé (RPE 1–10), null pour l'échauffement et les étirements. */
    val targetRpe: Int? = null,
    val note: String? = null,
) {
    /** Estimation réaliste : temps d'effort + repos entre séries + transition. */
    fun estimatedSeconds(): Int {
        val sides = if (perSide) 2 else 1
        val work = when {
            durationSec != null -> durationSec * sides
            else -> (((repsMin ?: 10) + (repsMax ?: repsMin ?: 10)) / 2.0 * SECONDS_PER_REP * sides).toInt()
        }
        return sets * work + (sets - 1).coerceAtLeast(0) * restSec + TRANSITION_SEC
    }

    companion object {
        const val SECONDS_PER_REP = 3.5
        const val TRANSITION_SEC = 30
    }
}

@Serializable
data class SessionPrescription(
    val focus: SessionFocus,
    val title: String,
    val plannedMinutes: Int,
    val intensity: Intensity,
    val exercises: List<PrescribedExercise>,
    val notes: List<String> = emptyList(),
    val isDeload: Boolean = false,
) {
    val estimatedMinutes: Int get() = (exercises.sumOf { it.estimatedSeconds() } + 59) / 60

    fun block(block: SessionBlock) = exercises.filter { it.block == block }
}
