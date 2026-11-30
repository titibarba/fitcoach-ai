package com.fitcoach.ai.core.data.repository

import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import com.fitcoach.ai.core.database.entity.FitnessGoalEntity
import com.fitcoach.ai.core.database.entity.ProfileWithGoals
import com.fitcoach.ai.core.database.entity.UserProfileEntity
import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.FitnessLevel
import com.fitcoach.ai.core.model.PhysicalLimitations
import com.fitcoach.ai.core.model.SessionDuration
import com.fitcoach.ai.core.model.Sex
import com.fitcoach.ai.core.model.SportActivity
import com.fitcoach.ai.core.model.TimeOfDay
import com.fitcoach.ai.core.model.TrainingExperience
import com.fitcoach.ai.core.model.TrainingLocation
import com.fitcoach.ai.core.model.TrainingType
import com.fitcoach.ai.core.model.UserProfile
import java.time.DayOfWeek

internal class ProfileMapper(private val cipher: SensitiveDataCipher) {

    fun toEntities(p: UserProfile): Pair<UserProfileEntity, List<FitnessGoalEntity>> {
        val profile = UserProfileEntity(
            firstName = p.firstName,
            age = p.age,
            heightCm = p.heightCm,
            weightKg = p.weightKg,
            sex = p.sex.name,
            fitnessLevel = p.fitnessLevel.name,
            experience = p.experience.name,
            activities = p.activities.joinNames(),
            availableDays = p.availableDays.joinNames(),
            sessionsPerWeek = p.sessionsPerWeek,
            sessionMinutes = p.sessionDuration.minutes,
            location = p.location.name,
            equipment = p.equipment.joinNames(),
            preferredTypes = p.preferredTypes.joinNames(),
            preferredTime = p.preferredTime.name,
            limitationsCipherText = if (p.limitations.isEmpty) null else cipher.encrypt(serialize(p.limitations)),
            createdAtEpochMs = p.createdAtEpochMs,
            updatedAtEpochMs = p.updatedAtEpochMs,
        )
        val goals = p.goals.mapIndexed { index, goal ->
            FitnessGoalEntity(profileId = profile.id, goal = goal.name, priority = index)
        }
        return profile to goals
    }

    fun toModel(row: ProfileWithGoals): UserProfile {
        val e = row.profile
        val days = e.availableDays.parseEnums<DayOfWeek>()
        return UserProfile(
            firstName = e.firstName,
            age = e.age,
            heightCm = e.heightCm,
            weightKg = e.weightKg,
            sex = enumOr(e.sex, Sex.UNSPECIFIED),
            fitnessLevel = enumOr(e.fitnessLevel, FitnessLevel.BEGINNER),
            experience = enumOr(e.experience, TrainingExperience.NONE),
            activities = e.activities.parseEnums<SportActivity>(),
            goals = row.goals.sortedBy { it.priority }
                .mapNotNull { runCatching { FitnessGoalType.valueOf(it.goal) }.getOrNull() }
                .ifEmpty { listOf(FitnessGoalType.GENERAL_FITNESS) },
            availableDays = days,
            sessionsPerWeek = e.sessionsPerWeek.coerceIn(1, days.size.coerceAtLeast(1)),
            sessionDuration = SessionDuration.entries.firstOrNull { it.minutes == e.sessionMinutes }
                ?: SessionDuration.MIN_30,
            location = enumOr(e.location, TrainingLocation.HOME),
            equipment = e.equipment.parseEnums<Equipment>(),
            preferredTypes = e.preferredTypes.parseEnums<TrainingType>(),
            preferredTime = enumOr(e.preferredTime, TimeOfDay.FLEXIBLE),
            limitations = e.limitationsCipherText
                ?.let { cipher.decrypt(it) }
                ?.let(::deserialize)
                ?: PhysicalLimitations(),
            createdAtEpochMs = e.createdAtEpochMs,
            updatedAtEpochMs = e.updatedAtEpochMs,
        )
    }

    private fun serialize(l: PhysicalLimitations) = l.areas.joinNames() + SEPARATOR + l.notes

    private fun deserialize(text: String): PhysicalLimitations {
        val areas = text.substringBefore(SEPARATOR)
        val notes = text.substringAfter(SEPARATOR, missingDelimiterValue = "")
        return PhysicalLimitations(areas.parseEnums<BodyArea>(), notes)
    }

    private companion object {
        const val SEPARATOR = "\n"
    }
}

private fun Collection<Enum<*>>.joinNames() = map { it.name }.sorted().joinToString(",")

private inline fun <reified T : Enum<T>> String.parseEnums(): Set<T> =
    split(',').filter { it.isNotBlank() }
        .mapNotNull { name -> enumValues<T>().firstOrNull { it.name == name } }
        .toSet()

private inline fun <reified T : Enum<T>> enumOr(name: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
