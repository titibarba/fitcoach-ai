package com.fitcoach.ai.feature.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.data.assistant.AssistantConfig
import com.fitcoach.ai.core.designsystem.component.SectionHeader
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

@Composable
fun AssistantSettingsScreen(onBack: () -> Unit, viewModel: AssistantSettingsViewModel = hiltViewModel()) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val testing by viewModel.testing.collectAsStateWithLifecycle()
    val current = config
    FitCoachScreen(title = "Assistant IA", screenTag = Routes.ASSISTANT_SETTINGS, onBack = onBack) {
        if (current == null) return@FitCoachScreen
        item { ServerCard(current, status, testing, viewModel::saveServer, viewModel::testConnection) }
        item { SectionHeader("Consentements", ContentMaxWidth.fillMaxWidth()) }
        item { ConsentCard(current, viewModel::update) }
        item { SectionHeader("Voix", ContentMaxWidth.fillMaxWidth()) }
        item {
            Card(ContentMaxWidth.fillMaxWidth()) {
                SwitchRow(
                    title = "Lire les réponses à voix haute",
                    subtitle = "Synthèse vocale de l'appareil, en français. La dictée utilise la reconnaissance vocale de votre appareil.",
                    checked = current.speakReplies,
                    tag = "switch_speak_replies",
                ) { v -> viewModel.update { it.copy(speakReplies = v) } }
            }
        }
    }
}

@Composable
private fun ServerCard(
    config: AssistantConfig,
    status: ServerStatus?,
    testing: Boolean,
    onSave: (String, String) -> Unit,
    onTest: () -> Unit,
) {
    var url by rememberSaveable(config.serverUrl) { mutableStateOf(config.serverUrl) }
    var token by rememberSaveable { mutableStateOf("") }
    Card(ContentMaxWidth.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Serveur intermédiaire", style = MaterialTheme.typography.titleMedium)
            Text(
                "L'application ne contient aucune clé d'API. Elle s'adresse à votre serveur intermédiaire " +
                    "(dossier « server » du projet), qui détient la clé et appelle Claude (Anthropic). " +
                    "Le jeton d'accès est chiffré sur cet appareil.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Adresse du serveur") },
                placeholder = { Text("https://fitcoach-ai-assistant.exemple.workers.dev") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth().testTag("assistant_url"),
            )
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("Jeton d'accès") },
                placeholder = { Text(if (config.accessToken.isNotEmpty()) "Jeton enregistré (laisser vide pour le conserver)" else "Jeton fourni par votre serveur") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().testTag("assistant_token"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { onSave(url, token); token = "" },
                    enabled = !testing,
                    modifier = Modifier.weight(1f).testTag("assistant_save"),
                ) { Text("Enregistrer") }
                OutlinedButton(
                    onClick = onTest,
                    enabled = !testing && config.serverUrl.isNotEmpty(),
                    modifier = Modifier.weight(1f).testTag("assistant_test"),
                ) { Text("Tester") }
            }
            if (testing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            status?.let {
                Text(
                    it.message,
                    color = if (it.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("assistant_status"),
                )
            }
        }
    }
}

@Composable
private fun ConsentCard(config: AssistantConfig, onUpdate: ((AssistantConfig) -> AssistantConfig) -> Unit) {
    Card(ContentMaxWidth.fillMaxWidth()) {
        Text(
            "Vos messages et les données que vous autorisez ci-dessous sont transmis à votre serveur puis à " +
                "Anthropic (fournisseur de Claude), dont les serveurs peuvent être situés hors du Québec et du Canada. " +
                "Ils servent uniquement à répondre à vos demandes. La conversation n'est pas enregistrée sur l'appareil " +
                "et vous pouvez retirer chaque consentement à tout moment.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
        HorizontalDivider()
        SwitchRow(
            title = "Utiliser l'assistant IA",
            subtitle = "J'accepte que mes messages soient envoyés au service d'IA.",
            checked = config.enabled,
            tag = "switch_assistant_enabled",
        ) { v -> onUpdate { it.copy(enabled = v) } }
        HorizontalDivider()
        SwitchRow(
            title = "Profil",
            subtitle = "Âge, taille, poids, niveau, objectifs, disponibilités, matériel.",
            checked = config.shareProfile,
            enabled = config.enabled,
            tag = "switch_share_profile",
        ) { v -> onUpdate { it.copy(shareProfile = v, shareLimitations = it.shareLimitations && v) } }
        HorizontalDivider()
        SwitchRow(
            title = "Limitations physiques (santé)",
            subtitle = "Zones sensibles et notes confidentielles. Consentement distinct ; nécessite le profil.",
            checked = config.shareLimitations,
            enabled = config.enabled && config.shareProfile,
            tag = "switch_share_limitations",
        ) { v -> onUpdate { it.copy(shareLimitations = v) } }
        HorizontalDivider()
        SwitchRow(
            title = "Programme",
            subtitle = "Séances prévues et exercices. Nécessaire pour que le coach propose des modifications.",
            checked = config.shareProgram,
            enabled = config.enabled,
            tag = "switch_share_program",
        ) { v -> onUpdate { it.copy(shareProgram = v) } }
        HorizontalDivider()
        SwitchRow(
            title = "Récupération (santé)",
            subtitle = "Ressenti du jour, symptômes signalés, FC au repos et sommeil. Consentement distinct ; vos remarques ne sont jamais envoyées.",
            checked = config.shareRecovery,
            enabled = config.enabled,
            tag = "switch_share_recovery",
        ) { v -> onUpdate { it.copy(shareRecovery = v) } }
        HorizontalDivider()
        SwitchRow(
            title = "Historique et progression",
            subtitle = "Séances réalisées, charges, répétitions, effort ressenti, records.",
            checked = config.shareHistory,
            enabled = config.enabled,
            tag = "switch_share_history",
        ) { v -> onUpdate { it.copy(shareHistory = v) } }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange, enabled = enabled, modifier = Modifier.testTag(tag)) },
    )
}
