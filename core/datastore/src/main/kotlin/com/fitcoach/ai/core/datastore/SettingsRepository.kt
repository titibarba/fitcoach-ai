package com.fitcoach.ai.core.datastore

import com.fitcoach.ai.core.model.AppSettings
import com.fitcoach.ai.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow

/** Source de vérité des préférences applicatives. */
interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setKeepScreenOnDuringWorkout(enabled: Boolean)
    suspend fun setOnboardingCompleted(completed: Boolean)

    /** Rétablit toutes les préférences par défaut. */
    suspend fun resetAll()
}
