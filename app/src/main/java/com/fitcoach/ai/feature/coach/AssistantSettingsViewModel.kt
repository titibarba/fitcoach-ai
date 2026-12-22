package com.fitcoach.ai.feature.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitcoach.ai.core.data.assistant.AssistantConfig
import com.fitcoach.ai.core.data.assistant.AssistantConfigRepository
import com.fitcoach.ai.core.data.assistant.AssistantSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Résultat affiché sous les champs du serveur. */
data class ServerStatus(val message: String, val ok: Boolean)

@HiltViewModel
class AssistantSettingsViewModel @Inject constructor(
    private val repository: AssistantConfigRepository,
    private val session: AssistantSession,
) : ViewModel() {

    val config: StateFlow<AssistantConfig?> = repository.config
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _status = MutableStateFlow<ServerStatus?>(null)
    val status: StateFlow<ServerStatus?> = _status.asStateFlow()

    private val _testing = MutableStateFlow(false)
    val testing: StateFlow<Boolean> = _testing.asStateFlow()

    /** Enregistre l'adresse (et le jeton s'il est saisi), puis vérifie la connexion. */
    fun saveServer(url: String, token: String) {
        val cleanUrl = url.trim()
        if (!AssistantConfig.isValidServerUrl(cleanUrl)) {
            _status.value = ServerStatus("Adresse invalide : elle doit commencer par https://", ok = false)
            return
        }
        if (token.isNotBlank() && token.trim().length < 16) {
            _status.value = ServerStatus("Jeton trop court (16 caractères minimum).", ok = false)
            return
        }
        viewModelScope.launch {
            repository.setServer(cleanUrl, token)
            test()
        }
    }

    fun testConnection() {
        viewModelScope.launch { test() }
    }

    private suspend fun test() {
        _testing.value = true
        _status.value = null
        val error = session.testConnection()
        _status.value = if (error == null) ServerStatus("Connexion réussie : le serveur accepte votre jeton.", ok = true) else ServerStatus(error, ok = false)
        _testing.value = false
    }

    fun update(transform: (AssistantConfig) -> AssistantConfig) {
        viewModelScope.launch {
            val current = repository.config.first()
            val next = transform(current)
            repository.update({ next }, current)
            // Retrait d'un consentement : la conversation en cours (qui peut contenir ces données) est effacée.
            val revoked = (current.enabled && !next.enabled) || (current.shareProfile && !next.shareProfile) ||
                (current.shareLimitations && !next.shareLimitations) || (current.shareProgram && !next.shareProgram) ||
                (current.shareHistory && !next.shareHistory) || (current.shareRecovery && !next.shareRecovery)
            if (revoked) session.clear()
        }
    }
}
