package com.fitcoach.ai.feature.coach

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.data.assistant.AssistantConfig
import com.fitcoach.ai.core.data.assistant.ChatEntry
import com.fitcoach.ai.core.data.assistant.ProposalStatus
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

/** Exemples de demandes proposés quand la conversation est vide. */
val coachSuggestions = listOf(
    "Je n'ai que 20 minutes aujourd'hui",
    "Je suis fatigué, adapte mon entraînement",
    "Remplace cet exercice par un exercice avec haltères",
    "Je veux améliorer mon endurance cardiovasculaire",
    "Analyse ma progression des quatre dernières semaines",
    "Prépare mon programme de la semaine prochaine",
)

@Composable
fun CoachScreen(onNavigate: (String) -> Unit, viewModel: CoachViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var voiceMessage by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !spoken.isNullOrBlank()) {
            // Le texte dicté est placé dans le champ : l'utilisateur le relit avant l'envoi.
            input = spoken
            voiceMessage = null
        }
    }
    val startVoice: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-CA")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Parlez à votre coach")
        if (intent.resolveActivity(context.packageManager) != null) {
            runCatching { voiceLauncher.launch(intent) }
                .onFailure { voiceMessage = "La saisie vocale n'est pas disponible sur cet appareil." }
        } else {
            voiceMessage = "La saisie vocale n'est pas disponible sur cet appareil."
        }
    }
    val cfg = config
    CoachContent(
        entries = state.entries,
        busy = state.busy,
        config = cfg,
        input = input,
        voiceMessage = voiceMessage,
        onInputChange = { input = it },
        onSend = { if (viewModel.send(input)) input = "" },
        onSuggestion = { input = it },
        onVoice = startVoice,
        onDecide = viewModel::decide,
        onClear = viewModel::clear,
        onToggleSpeak = { viewModel.setSpeakReplies(!(cfg?.speakReplies ?: false)) },
        onOpenSettings = { onNavigate(Routes.ASSISTANT_SETTINGS) },
    )
}

@Composable
fun CoachContent(
    entries: List<ChatEntry>,
    busy: Boolean,
    config: AssistantConfig?,
    input: String,
    voiceMessage: String?,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onSuggestion: (String) -> Unit,
    onVoice: () -> Unit,
    onDecide: (Long, Boolean) -> Unit,
    onClear: () -> Unit,
    onToggleSpeak: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val listState = rememberLazyListState()
    val configured = config?.isConfigured == true
    // Toujours afficher le dernier élément de la conversation.
    LaunchedEffect(entries.size, busy) {
        val count = listState.layoutInfo.totalItemsCount
        if (count > 0 && entries.isNotEmpty()) listState.animateScrollToItem(count - 1)
    }
    FitCoachScreen(
        title = "Coach IA",
        screenTag = Routes.COACH,
        listState = listState,
        actions = {
            if (configured) {
                IconButton(onClick = onToggleSpeak, modifier = Modifier.testTag("coach_toggle_speak")) {
                    if (config?.speakReplies == true) Icon(Icons.AutoMirrored.Filled.VolumeUp, "Désactiver la lecture vocale")
                    else Icon(Icons.AutoMirrored.Filled.VolumeOff, "Activer la lecture vocale")
                }
                if (entries.isNotEmpty()) {
                    IconButton(onClick = onClear, modifier = Modifier.testTag("coach_clear")) {
                        Icon(Icons.Filled.DeleteSweep, "Effacer la conversation")
                    }
                }
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("coach_open_settings")) {
                Icon(Icons.Filled.Settings, "Réglages de l'assistant")
            }
        },
        bottomBar = {
            if (configured) {
                ChatInputBar(input, busy, onInputChange, onSend, onVoice)
            }
        },
    ) {
        if (config == null) return@FitCoachScreen
        if (!configured) {
            item { NotConfiguredCard(onOpenSettings) }
            return@FitCoachScreen
        }
        if (entries.isEmpty()) {
            item { IntroCard(config) }
            coachSuggestions.forEachIndexed { i, s ->
                item {
                    SuggestionChip(
                        onClick = { onSuggestion(s) },
                        label = { Text("« $s »") },
                        modifier = ContentMaxWidth.fillMaxWidth().testTag("coach_suggestion_$i"),
                    )
                }
            }
        }
        voiceMessage?.let { msg ->
            item { Text(msg, color = MaterialTheme.colorScheme.error, modifier = ContentMaxWidth.fillMaxWidth().testTag("coach_voice_message")) }
        }
        entries.forEach { entry ->
            item(key = "entry_${entry.id}") { ChatEntryView(entry, onDecide) }
        }
        if (busy && entries.lastOrNull() !is ChatEntry.ProposalCard) {
            item(key = "busy") {
                Row(
                    ContentMaxWidth.fillMaxWidth().testTag("coach_busy"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Le coach réfléchit…", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun ChatInputBar(input: String, busy: Boolean, onInputChange: (String) -> Unit, onSend: () -> Unit, onVoice: () -> Unit) {
    Surface(tonalElevation = 3.dp, modifier = Modifier.imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onVoice, enabled = !busy, modifier = Modifier.testTag("coach_voice")) {
                Icon(Icons.Filled.Mic, contentDescription = "Dicter un message")
            }
            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                placeholder = { Text("Écrivez à votre coach…") },
                maxLines = 4,
                modifier = Modifier.weight(1f).testTag("coach_input"),
            )
            FilledIconButton(
                onClick = onSend,
                enabled = !busy && input.isNotBlank(),
                modifier = Modifier.size(52.dp).testTag("coach_send"),
            ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Envoyer") }
        }
    }
}

@Composable
private fun NotConfiguredCard(onOpenSettings: () -> Unit) {
    Card(
        modifier = ContentMaxWidth.fillMaxWidth().testTag("coach_not_configured"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Assistant non configuré", style = MaterialTheme.typography.titleMedium)
            Text(
                "L'assistant passe par votre serveur intermédiaire sécurisé : aucune clé d'API n'est stockée dans " +
                    "l'application. Renseignez l'adresse du serveur et votre jeton d'accès, puis choisissez les " +
                    "données que vous acceptez de partager.\n\nVotre programme, vos séances et votre suivi " +
                    "fonctionnent sans l'assistant, hors ligne.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth().testTag("coach_configure")) {
                Text("Configurer l'assistant")
            }
        }
    }
}

@Composable
private fun IntroCard(config: AssistantConfig) {
    val shared = buildList {
        if (config.shareProfile) add("profil")
        if (config.shareLimitations) add("limitations physiques")
        if (config.shareProgram) add("programme")
        if (config.shareHistory) add("historique et progression")
        if (config.shareRecovery) add("récupération")
    }
    Card(ContentMaxWidth.fillMaxWidth().testTag("coach_intro")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Votre coach IA", style = MaterialTheme.typography.titleMedium)
            Text(
                if (shared.isEmpty()) "Aucune donnée partagée : le coach répondra de façon générale, sans voir votre profil ni vos séances."
                else "Données que le coach peut consulter : ${shared.joinToString(", ")}.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("coach_shared_summary"),
            )
            Text(
                "Toute modification de votre programme vous est d'abord proposée : rien n'est changé sans votre accord. " +
                    "Le coach ne remplace pas un professionnel de la santé.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChatEntryView(entry: ChatEntry, onDecide: (Long, Boolean) -> Unit) {
    when (entry) {
        is ChatEntry.User -> Bubble(entry.text, mine = true, tag = "coach_user_${entry.id}")
        is ChatEntry.Assistant -> Bubble(entry.text, mine = false, tag = "coach_reply_${entry.id}")
        is ChatEntry.Activity -> Text(
            entry.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = ContentMaxWidth.fillMaxWidth().testTag("coach_activity_${entry.id}"),
        )
        is ChatEntry.Error -> Card(
            modifier = ContentMaxWidth.fillMaxWidth().testTag("coach_error").semantics { liveRegion = LiveRegionMode.Polite },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        ) {
            Text(entry.text, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
        }
        is ChatEntry.ProposalCard -> ProposalView(entry, onDecide)
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean, tag: String) {
    Box(ContentMaxWidth.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 560.dp).testTag(tag),
        ) {
            Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
        }
    }
}

@Composable
private fun ProposalView(card: ChatEntry.ProposalCard, onDecide: (Long, Boolean) -> Unit) {
    Card(
        modifier = ContentMaxWidth.fillMaxWidth().testTag("coach_proposal_${card.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Proposition du coach", style = MaterialTheme.typography.labelLarge)
            Text(card.proposal.title, style = MaterialTheme.typography.titleMedium)
            if (card.proposal.details.isNotBlank()) Text(card.proposal.details, style = MaterialTheme.typography.bodyMedium)
            when (card.status) {
                ProposalStatus.PENDING -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onDecide(card.id, true) }, modifier = Modifier.weight(1f).testTag("proposal_accept")) { Text("Appliquer") }
                    OutlinedButton(onClick = { onDecide(card.id, false) }, modifier = Modifier.weight(1f).testTag("proposal_decline")) { Text("Refuser") }
                }
                ProposalStatus.APPLIED -> Text("✓ Appliqué. ${card.result.orEmpty()}", modifier = Modifier.testTag("proposal_applied"))
                ProposalStatus.DECLINED -> Text("Refusé : rien n'a été modifié.", modifier = Modifier.testTag("proposal_declined"))
                ProposalStatus.FAILED -> Text(
                    "Non appliqué. ${card.result.orEmpty()}",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("proposal_failed"),
                )
            }
        }
    }
}
