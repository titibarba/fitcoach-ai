package com.fitcoach.ai.core.data.repository

import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.datastore.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Droit à l'effacement : supprime toutes les données personnelles stockées sur l'appareil. */
class UserDataEraser @Inject constructor(
    private val database: FitCoachDatabase,
    private val settingsRepository: SettingsRepository,
    private val cipher: SensitiveDataCipher,
    private val assistantSession: com.fitcoach.ai.core.data.assistant.AssistantSession,
    private val healthDataSource: com.fitcoach.ai.core.data.health.HealthDataSource,
) {
    /**
     * Non interruptible : l'effacement de la base fait quitter l'écran appelant (retour à la configuration initiale),
     * ce qui annulerait sinon la suite. La base est effacée en dernier pour la même raison.
     */
    suspend fun eraseAll() = withContext(NonCancellable + Dispatchers.IO) {
        assistantSession.clear()
        settingsRepository.resetAll() // efface aussi la configuration de l'assistant et de la nutrition (même DataStore)
        // Retire aussi les autorisations Health Connect accordées à l'application.
        runCatching { healthDataSource.revokeAll() }
        database.clearAllTables()
        runCatching { cipher.destroyKey() }
    }
}
