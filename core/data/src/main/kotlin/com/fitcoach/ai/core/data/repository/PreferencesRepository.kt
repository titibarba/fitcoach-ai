package com.fitcoach.ai.core.data.repository

import com.fitcoach.ai.core.database.dao.UserPreferencesDao
import com.fitcoach.ai.core.database.entity.UserPreferencesEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import javax.inject.Inject

data class TrainingPreferences(
    val remindersEnabled: Boolean = false,
    /** Minutes depuis minuit (ex. 18 h 00 = 1080). */
    val reminderMinuteOfDay: Int = 18 * 60,
    val aiAssistantConsent: Boolean = false,
    val healthConnectConsent: Boolean = false,
)

interface PreferencesRepository {
    val preferences: Flow<TrainingPreferences>
    suspend fun setReminders(enabled: Boolean, minuteOfDay: Int)
    suspend fun setHealthConnectConsent(enabled: Boolean)
}

class OfflinePreferencesRepository @Inject constructor(
    private val dao: UserPreferencesDao,
    private val clock: Clock,
) : PreferencesRepository {
    override val preferences: Flow<TrainingPreferences> = dao.observe().map { e ->
        e?.let { TrainingPreferences(it.remindersEnabled, it.reminderMinuteOfDay, it.aiAssistantConsent, it.healthConnectConsent) }
            ?: TrainingPreferences()
    }

    override suspend fun setReminders(enabled: Boolean, minuteOfDay: Int) {
        val current = dao.observe().first() ?: UserPreferencesEntity()
        dao.upsert(current.copy(remindersEnabled = enabled, reminderMinuteOfDay = minuteOfDay.coerceIn(0, 24 * 60 - 1)))
    }

    override suspend fun setHealthConnectConsent(enabled: Boolean) {
        val current = dao.observe().first() ?: UserPreferencesEntity()
        // Date du consentement conservée (Loi 25 : preuve du consentement et de son retrait).
        dao.upsert(current.copy(healthConnectConsent = enabled, consentUpdatedAtEpochMs = clock.millis()))
    }
}
