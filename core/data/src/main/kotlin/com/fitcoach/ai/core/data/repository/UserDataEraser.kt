package com.fitcoach.ai.core.data.repository

import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.datastore.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Droit à l'effacement : supprime toutes les données personnelles stockées sur l'appareil. */
class UserDataEraser @Inject constructor(
    private val database: FitCoachDatabase,
    private val settingsRepository: SettingsRepository,
    private val cipher: SensitiveDataCipher,
) {
    suspend fun eraseAll() {
        withContext(Dispatchers.IO) { database.clearAllTables() }
        settingsRepository.resetAll()
        runCatching { cipher.destroyKey() }
    }
}
