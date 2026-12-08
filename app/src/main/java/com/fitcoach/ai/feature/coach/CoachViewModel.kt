package com.fitcoach.ai.feature.coach

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitcoach.ai.core.data.assistant.AssistantConfig
import com.fitcoach.ai.core.data.assistant.AssistantConfigRepository
import com.fitcoach.ai.core.data.assistant.AssistantSession
import com.fitcoach.ai.core.data.assistant.AssistantUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class CoachViewModel @Inject constructor(
    private val session: AssistantSession,
    private val configRepository: AssistantConfigRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val state: StateFlow<AssistantUiState> = session.state

    /** null tant que la configuration n'est pas lue (évite d'afficher brièvement « non configuré »). */
    val config: StateFlow<AssistantConfig?> = configRepository.config
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var lastSpokenId = session.state.value.lastReply?.id ?: 0L
    private fun alreadySpoken(id: Long): Boolean = (id <= lastSpokenId).also { if (!it) lastSpokenId = id }

    init {
        // Lecture vocale des réponses, seulement si l'utilisateur l'a activée.
        viewModelScope.launch {
            session.state.map { it.lastReply }.distinctUntilChanged().collect { reply ->
                if (reply != null && config.value?.speakReplies == true && !alreadySpoken(reply.id)) speak(reply.text)
            }
        }
    }

    fun send(text: String): Boolean = session.submit(text)

    fun decide(entryId: Long, accept: Boolean) = session.decide(entryId, accept)

    fun clear() {
        stopSpeaking()
        session.clear()
    }

    fun setSpeakReplies(enabled: Boolean) {
        val current = config.value ?: return
        if (!enabled) stopSpeaking()
        viewModelScope.launch { configRepository.update({ it.copy(speakReplies = enabled) }, current) }
    }

    private fun speak(text: String) {
        val engine = tts
        if (engine != null && ttsReady) {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "reply")
            return
        }
        if (engine != null) return // initialisation en cours
        tts = TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                val french = Locale.CANADA_FRENCH
                tts?.language = if (tts?.isLanguageAvailable(french) ?: TextToSpeech.LANG_NOT_SUPPORTED >= TextToSpeech.LANG_AVAILABLE) french else Locale.FRENCH
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "reply")
            }
        }
    }

    private fun stopSpeaking() {
        tts?.stop()
    }

    override fun onCleared() {
        tts?.shutdown()
        tts = null
    }
}
