package com.fitcoach.ai.core.data.assistant

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Réglages de l'assistant. Le jeton d'accès au serveur intermédiaire est chiffré (Android Keystore) ;
 * aucune clé d'API Anthropic n'existe dans l'application.
 */
data class AssistantConfig(
    val serverUrl: String = "",
    val accessToken: String = "",
    /** Consentement global à l'utilisation de l'assistant (envoi des messages au service d'IA). */
    val enabled: Boolean = false,
    val shareProfile: Boolean = false,
    val shareProgram: Boolean = false,
    val shareHistory: Boolean = false,
    /** Données de santé : consentement distinct. */
    val shareLimitations: Boolean = false,
    /** Récupération (ressenti, symptômes, FC au repos, sommeil) : données de santé, consentement distinct. */
    val shareRecovery: Boolean = false,
    val speakReplies: Boolean = false,
) {
    val isConfigured: Boolean get() = isValidServerUrl(serverUrl) && accessToken.length >= 16 && enabled

    companion object {
        /** HTTPS obligatoire, sauf adresses locales (développement, émulateur, tests). */
        fun isValidServerUrl(url: String): Boolean {
            val u = url.trim()
            if (u.startsWith("https://") && u.length > "https://".length) return true
            return listOf("http://localhost", "http://127.0.0.1", "http://10.0.2.2").any { u.startsWith(it) }
        }
    }
}

@Singleton
class AssistantConfigRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SensitiveDataCipher,
) {
    val config: Flow<AssistantConfig> = dataStore.data.map { p ->
        AssistantConfig(
            serverUrl = p[URL].orEmpty(),
            accessToken = p[TOKEN]?.let { cipher.decrypt(it) }.orEmpty(),
            enabled = p[ENABLED] ?: false,
            shareProfile = p[PROFILE] ?: false,
            shareProgram = p[PROGRAM] ?: false,
            shareHistory = p[HISTORY] ?: false,
            shareLimitations = p[LIMITATIONS] ?: false,
            shareRecovery = p[RECOVERY] ?: false,
            speakReplies = p[SPEAK] ?: false,
        )
    }

    suspend fun setServer(url: String, token: String) {
        dataStore.edit {
            it[URL] = url.trim().trimEnd('/')
            if (token.isNotBlank()) it[TOKEN] = cipher.encrypt(token.trim())
        }
    }

    suspend fun update(transform: (AssistantConfig) -> AssistantConfig, current: AssistantConfig) {
        val n = transform(current)
        dataStore.edit {
            it[ENABLED] = n.enabled
            it[PROFILE] = n.shareProfile
            it[PROGRAM] = n.shareProgram
            it[HISTORY] = n.shareHistory
            // Les limitations ne peuvent être partagées qu'avec le profil.
            it[LIMITATIONS] = n.shareLimitations && n.shareProfile
            it[RECOVERY] = n.shareRecovery
            it[SPEAK] = n.speakReplies
        }
    }

    private companion object {
        val URL = stringPreferencesKey("assistant_server_url")
        val TOKEN = stringPreferencesKey("assistant_token_cipher")
        val ENABLED = booleanPreferencesKey("assistant_enabled")
        val PROFILE = booleanPreferencesKey("assistant_share_profile")
        val PROGRAM = booleanPreferencesKey("assistant_share_program")
        val HISTORY = booleanPreferencesKey("assistant_share_history")
        val LIMITATIONS = booleanPreferencesKey("assistant_share_limitations")
        val SPEAK = booleanPreferencesKey("assistant_speak_replies")
        val RECOVERY = booleanPreferencesKey("assistant_share_recovery")
    }
}
