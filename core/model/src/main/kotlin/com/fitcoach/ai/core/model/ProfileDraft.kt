package com.fitcoach.ai.core.model

import java.time.DayOfWeek

/** Sections du profil : étapes de l'assistant et blocs modifiables dans l'écran Profil. */
enum class ProfileSection { BODY, EXPERIENCE, GOALS, AVAILABILITY, EQUIPMENT, PREFERENCES }

enum class ProfileError(val section: ProfileSection) {
    FIRST_NAME_TOO_LONG(ProfileSection.BODY),
    AGE_REQUIRED(ProfileSection.BODY),
    AGE_OUT_OF_RANGE(ProfileSection.BODY),
    HEIGHT_REQUIRED(ProfileSection.BODY),
    HEIGHT_OUT_OF_RANGE(ProfileSection.BODY),
    WEIGHT_REQUIRED(ProfileSection.BODY),
    WEIGHT_OUT_OF_RANGE(ProfileSection.BODY),
    GOAL_REQUIRED(ProfileSection.GOALS),
    DAY_REQUIRED(ProfileSection.AVAILABILITY),
    SESSIONS_OUT_OF_RANGE(ProfileSection.AVAILABILITY),
    NOTES_TOO_LONG(ProfileSection.PREFERENCES),
}

object ProfileLimits {
    val AGE = 14..100
    val HEIGHT_CM = 100..250
    val WEIGHT_KG = 30.0..300.0
    const val FIRST_NAME_MAX = 40
    const val NOTES_MAX = 500
}

/**
 * Brouillon de profil saisi dans les formulaires (texte brut pour les nombres).
 * Toute la validation est ici, indépendante de l'interface, donc testable.
 */
data class ProfileDraft(
    val firstName: String = "",
    val ageText: String = "",
    val heightText: String = "",
    val weightText: String = "",
    val sex: Sex = Sex.UNSPECIFIED,
    val fitnessLevel: FitnessLevel = FitnessLevel.BEGINNER,
    val experience: TrainingExperience = TrainingExperience.NONE,
    val activities: Set<SportActivity> = emptySet(),
    val goals: List<FitnessGoalType> = emptyList(),
    val availableDays: Set<DayOfWeek> = emptySet(),
    /** null = valeur suggérée automatiquement. */
    val sessionsPerWeekOverride: Int? = null,
    val sessionDuration: SessionDuration = SessionDuration.MIN_30,
    val location: TrainingLocation = TrainingLocation.HOME,
    val equipment: Set<Equipment> = emptySet(),
    val preferredTypes: Set<TrainingType> = emptySet(),
    val preferredTime: TimeOfDay = TimeOfDay.FLEXIBLE,
    val limitedAreas: Set<BodyArea> = emptySet(),
    val limitationNotes: String = "",
    val createdAtEpochMs: Long? = null,
) {
    val age: Int? get() = ageText.trim().toIntOrNull()
    val heightCm: Int? get() = heightText.trim().toIntOrNull()
    val weightKg: Double? get() = weightText.trim().replace(',', '.').toDoubleOrNull()

    val suggestedSessions: Int get() = suggestedSessionsPerWeek(availableDays.size, fitnessLevel)
    val sessionsPerWeek: Int get() = sessionsPerWeekOverride ?: suggestedSessions

    fun toggleGoal(goal: FitnessGoalType) = copy(goals = if (goal in goals) goals - goal else goals + goal)

    fun toggleDay(day: DayOfWeek): ProfileDraft {
        val days = if (day in availableDays) availableDays - day else availableDays + day
        val override = sessionsPerWeekOverride?.coerceAtMost(days.size)?.takeIf { it >= 1 }
        return copy(availableDays = days, sessionsPerWeekOverride = override)
    }

    fun validate(section: ProfileSection): Set<ProfileError> = buildSet {
        when (section) {
            ProfileSection.BODY -> {
                if (firstName.trim().length > ProfileLimits.FIRST_NAME_MAX) add(ProfileError.FIRST_NAME_TOO_LONG)
                when (val a = age) {
                    null -> add(ProfileError.AGE_REQUIRED)
                    !in ProfileLimits.AGE -> add(ProfileError.AGE_OUT_OF_RANGE)
                }
                when (val h = heightCm) {
                    null -> add(ProfileError.HEIGHT_REQUIRED)
                    !in ProfileLimits.HEIGHT_CM -> add(ProfileError.HEIGHT_OUT_OF_RANGE)
                }
                when (val w = weightKg) {
                    null -> add(ProfileError.WEIGHT_REQUIRED)
                    !in ProfileLimits.WEIGHT_KG -> add(ProfileError.WEIGHT_OUT_OF_RANGE)
                }
            }
            ProfileSection.EXPERIENCE -> Unit
            ProfileSection.GOALS -> if (goals.isEmpty()) add(ProfileError.GOAL_REQUIRED)
            ProfileSection.AVAILABILITY -> {
                if (availableDays.isEmpty()) add(ProfileError.DAY_REQUIRED)
                else if (sessionsPerWeek !in 1..availableDays.size) add(ProfileError.SESSIONS_OUT_OF_RANGE)
            }
            ProfileSection.EQUIPMENT -> Unit
            ProfileSection.PREFERENCES ->
                if (limitationNotes.length > ProfileLimits.NOTES_MAX) add(ProfileError.NOTES_TOO_LONG)
        }
    }

    fun validateAll(): Set<ProfileError> = ProfileSection.entries.flatMap { validate(it) }.toSet()

    /** Convertit un brouillon valide en profil. Lève une exception si le brouillon est invalide. */
    fun toProfile(nowEpochMs: Long): UserProfile {
        val errors = validateAll()
        require(errors.isEmpty()) { "Profil invalide : $errors" }
        return UserProfile(
            firstName = firstName.trim(),
            age = age!!,
            heightCm = heightCm!!,
            weightKg = weightKg!!,
            sex = sex,
            fitnessLevel = fitnessLevel,
            experience = experience,
            activities = activities,
            goals = goals,
            availableDays = availableDays,
            sessionsPerWeek = sessionsPerWeek,
            sessionDuration = sessionDuration,
            location = location,
            equipment = equipment,
            preferredTypes = preferredTypes,
            preferredTime = preferredTime,
            limitations = PhysicalLimitations(limitedAreas, limitationNotes.trim()),
            createdAtEpochMs = createdAtEpochMs ?: nowEpochMs,
            updatedAtEpochMs = nowEpochMs,
        )
    }

    companion object {
        fun from(profile: UserProfile) = ProfileDraft(
            firstName = profile.firstName,
            ageText = profile.age.toString(),
            heightText = profile.heightCm.toString(),
            weightText = formatWeight(profile.weightKg),
            sex = profile.sex,
            fitnessLevel = profile.fitnessLevel,
            experience = profile.experience,
            activities = profile.activities,
            goals = profile.goals,
            availableDays = profile.availableDays,
            sessionsPerWeekOverride = profile.sessionsPerWeek,
            sessionDuration = profile.sessionDuration,
            location = profile.location,
            equipment = profile.equipment,
            preferredTypes = profile.preferredTypes,
            preferredTime = profile.preferredTime,
            limitedAreas = profile.limitations.areas,
            limitationNotes = profile.limitations.notes,
            createdAtEpochMs = profile.createdAtEpochMs,
        )

        fun formatWeight(kg: Double): String =
            if (kg % 1.0 == 0.0) kg.toInt().toString() else kg.toString().replace('.', ',')
    }
}
