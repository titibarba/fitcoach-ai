package com.fitcoach.ai.core.model

import java.time.DayOfWeek

enum class Sex { FEMALE, MALE, UNSPECIFIED }

enum class FitnessLevel { BEGINNER, INTERMEDIATE, ADVANCED }

enum class TrainingExperience { NONE, LESS_THAN_ONE_YEAR, ONE_TO_THREE_YEARS, MORE_THAN_THREE_YEARS }

enum class FitnessGoalType {
    GENERAL_FITNESS, STRENGTH, MUSCLE_GAIN, ENDURANCE, CARDIO_CAPACITY,
    FAT_LOSS, MOBILITY, POSTURE, LONG_TERM_HEALTH,
}

enum class SportActivity {
    RUNNING, CYCLING, SWIMMING, WALKING, HIKING, WEIGHT_TRAINING, YOGA,
    TEAM_SPORTS, RACKET_SPORTS, MARTIAL_ARTS, SKIING, CLIMBING, DANCE,
}

/** Le poids du corps est toujours disponible : il n'est pas listé ici. */
enum class Equipment {
    DUMBBELLS, BARBELL, KETTLEBELL, RESISTANCE_BANDS, MACHINES, BENCH, PULL_UP_BAR,
    STATIONARY_BIKE, TREADMILL, ROWER, BICYCLE, JUMP_ROPE, YOGA_MAT,
}

enum class TrainingLocation { HOME, GYM, OUTDOOR, MIXED }

enum class SessionDuration(val minutes: Int) { MIN_15(15), MIN_20(20), MIN_30(30), MIN_45(45), MIN_60(60) }

enum class TrainingType { STRENGTH, CARDIO, MOBILITY }

enum class TimeOfDay { MORNING, NOON, EVENING, FLEXIBLE }

enum class BodyArea { NECK, SHOULDER, ELBOW, WRIST, UPPER_BACK, LOWER_BACK, HIP, KNEE, ANKLE }

/** Limitations déclarées volontairement. Données de santé : facultatives et chiffrées au repos. */
data class PhysicalLimitations(
    val areas: Set<BodyArea> = emptySet(),
    val notes: String = "",
) {
    val isEmpty: Boolean get() = areas.isEmpty() && notes.isBlank()
}

data class UserProfile(
    val firstName: String,
    val age: Int,
    val heightCm: Int,
    val weightKg: Double,
    val sex: Sex,
    val fitnessLevel: FitnessLevel,
    val experience: TrainingExperience,
    val activities: Set<SportActivity>,
    /** Objectifs par ordre de priorité (le premier est l'objectif principal). */
    val goals: List<FitnessGoalType>,
    val availableDays: Set<DayOfWeek>,
    val sessionsPerWeek: Int,
    val sessionDuration: SessionDuration,
    val location: TrainingLocation,
    val equipment: Set<Equipment>,
    val preferredTypes: Set<TrainingType>,
    val preferredTime: TimeOfDay,
    val limitations: PhysicalLimitations,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
) {
    init {
        require(goals.isNotEmpty()) { "Au moins un objectif est requis" }
        require(sessionsPerWeek in 1..availableDays.size) { "Séances hors des disponibilités" }
    }

    val primaryGoal: FitnessGoalType get() = goals.first()
}

/**
 * Nombre de séances suggéré : on ne remplit jamais systématiquement toutes les journées
 * disponibles (une journée de marge dès 3 jours disponibles) et on plafonne selon le niveau.
 */
fun suggestedSessionsPerWeek(availableDays: Int, level: FitnessLevel): Int {
    if (availableDays <= 0) return 0
    val levelCap = when (level) {
        FitnessLevel.BEGINNER -> 3
        FitnessLevel.INTERMEDIATE -> 4
        FitnessLevel.ADVANCED -> 5
    }
    val withMargin = if (availableDays >= 3) availableDays - 1 else availableDays
    return minOf(withMargin, levelCap).coerceAtLeast(1)
}
