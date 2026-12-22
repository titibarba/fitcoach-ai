package com.fitcoach.ai.feature.recovery

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.data.health.HealthAvailability
import com.fitcoach.ai.core.data.repository.RecoveryDay
import com.fitcoach.ai.core.data.repository.RecoveryOverview
import com.fitcoach.ai.core.data.repository.ScheduledSession
import com.fitcoach.ai.core.designsystem.component.ChartEntry
import com.fitcoach.ai.core.designsystem.component.LineChart
import com.fitcoach.ai.core.designsystem.component.SectionHeader
import com.fitcoach.ai.core.designsystem.theme.TrainingColors
import com.fitcoach.ai.core.engine.DailyCheckIn
import com.fitcoach.ai.core.engine.IndicatorStatus
import com.fitcoach.ai.core.engine.Readiness
import com.fitcoach.ai.core.engine.RecoveryAnalyzer
import com.fitcoach.ai.core.engine.WarningSymptom
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun RecoveryScreen(onBack: () -> Unit, viewModel: RecoveryViewModel = hiltViewModel()) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val todaySession by viewModel.todaySession.collectAsStateWithLifecycle()
    val health by viewModel.health.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(viewModel.permissionContract()) { viewModel.onPermissionsResult(it) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshHealth() }
    val requestPermissions = {
        runCatching { permissionLauncher.launch(viewModel.permissions) }
    }
    FitCoachScreen(title = "Récupération", screenTag = Routes.RECOVERY, onBack = onBack) {
        val o = overview ?: return@FitCoachScreen
        item { ReadinessCard(o, todaySession, onAdapt = viewModel::adaptTodaySession) }
        message?.let { item { Text(it, color = MaterialTheme.colorScheme.primary, modifier = ContentMaxWidth.fillMaxWidth().testTag("recovery_message")) } }
        item { SectionHeader("Ressenti du jour", ContentMaxWidth.fillMaxWidth()) }
        item(key = "checkin_${o.todayEntry?.date}") { CheckInCard(o.todayEntry, onSave = viewModel::saveCheckIn) }
        item { SectionHeader("Health Connect", ContentMaxWidth.fillMaxWidth()) }
        item {
            HealthConnectCard(
                state = health,
                onConnect = { viewModel.giveConsent(); requestPermissions() },
                onRequestPermissions = { requestPermissions() },
                onSync = viewModel::sync,
                onDisconnect = viewModel::disconnect,
                onInstall = {
                    val uri = Uri.parse("market://details?id=com.google.android.apps.healthdata&url=healthconnect%3A%2F%2Fonboarding")
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.android.vending"))
                    } catch (_: ActivityNotFoundException) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")))
                    }
                },
            )
        }
        if (o.days.size >= 2) {
            item { SectionHeader("Tendances (30 jours)", ContentMaxWidth.fillMaxWidth()) }
            trendCharts(o)
        }
        item { Disclaimer() }
    }
}

private val dayFormat = DateTimeFormatter.ofPattern("d MMM", Locale.CANADA_FRENCH)

private fun androidx.compose.foundation.lazy.LazyListScope.trendCharts(o: RecoveryOverview) {
    val readinessEntries = o.days.mapNotNull { d ->
        RecoveryAnalyzer.readinessOf(d.toInput(), o.report.restingHrBaseline)?.let { r ->
            ChartEntry(d.date.format(dayFormat), d.date.format(dayFormat), (4 - r.ordinal).toDouble())
        }
    }
    if (readinessEntries.size >= 2) item {
        LineChart("Forme (4 = bonne, 1 = arrêt)", readinessEntries, TrainingColors.Recovery,
            { readinessLabel(Readiness.entries[4 - it.toInt()]) }, "chart_readiness", ContentMaxWidth.fillMaxWidth())
    }
    val sleep = o.days.mapNotNull { d -> d.sleepMinutes?.let { ChartEntry(d.date.format(dayFormat), d.date.format(dayFormat), it / 60.0) } }
    if (sleep.size >= 2) item {
        LineChart("Sommeil (heures)", sleep, TrainingColors.Recovery, { RecoveryAnalyzer.formatDuration((it * 60).toInt()) },
            "chart_sleep", ContentMaxWidth.fillMaxWidth())
    }
    val hr = o.days.mapNotNull { d -> d.restingHeartRate?.let { ChartEntry(d.date.format(dayFormat), d.date.format(dayFormat), it.toDouble()) } }
    if (hr.size >= 2) item {
        LineChart("FC au repos (bpm)", hr, TrainingColors.Cardio, { "${it.toInt()} bpm" }, "chart_resting_hr", ContentMaxWidth.fillMaxWidth())
    }
    val fatigue = o.days.mapNotNull { d -> d.checkIn?.fatigue?.let { ChartEntry(d.date.format(dayFormat), d.date.format(dayFormat), it.toDouble()) } }
    if (fatigue.size >= 2) item {
        LineChart("Fatigue ressentie (1 à 5)", fatigue, TrainingColors.Strength, { "${it.toInt()} / 5" }, "chart_fatigue", ContentMaxWidth.fillMaxWidth())
    }
}

fun readinessLabel(r: Readiness): String = when (r) {
    Readiness.GOOD -> "Bonne forme"
    Readiness.MODERATE -> "Forme moyenne"
    Readiness.POOR -> "Fatigue importante"
    Readiness.STOP -> "Arrêt recommandé"
}

@Composable
private fun ReadinessCard(o: RecoveryOverview, todaySession: ScheduledSession?, onAdapt: () -> Unit) {
    val r = o.report.readiness
    val colors = when (r) {
        Readiness.STOP -> CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        Readiness.POOR, Readiness.MODERATE -> CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        else -> CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    }
    Card(ContentMaxWidth.fillMaxWidth().testTag("recovery_readiness"), colors = colors) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (r == null) "Comment vous sentez-vous aujourd'hui ?" else readinessLabel(r),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("recovery_readiness_label"),
            )
            if (r == null) {
                Text("Renseignez votre ressenti ci-dessous : votre séance pourra être adaptée à votre forme.", style = MaterialTheme.typography.bodyMedium)
            }
            o.report.messages.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            o.report.indicators.forEach { ind ->
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(ind.label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        ind.value,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (ind.status == IndicatorStatus.WATCH) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                }
                ind.explanation?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            if (todaySession != null && r != null && r != Readiness.GOOD) {
                Text("Séance prévue aujourd'hui : ${todaySession.prescription.title}", style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onAdapt, modifier = Modifier.fillMaxWidth().testTag("recovery_adapt_today")) {
                    Text(
                        when (r) {
                            Readiness.STOP -> "Annuler la séance du jour"
                            Readiness.POOR -> "Remplacer par une récupération active"
                            else -> "Alléger la séance du jour"
                        },
                    )
                }
            }
        }
    }
}

private data class Scale(val key: String, val label: String, val low: String, val high: String)

private val scales = listOf(
    Scale("sleep", "Qualité du sommeil", "Très mauvaise", "Excellente"),
    Scale("fatigue", "Fatigue", "Aucune", "Épuisé"),
    Scale("soreness", "Courbatures", "Aucune", "Très fortes"),
    Scale("energy", "Énergie", "Très basse", "Très haute"),
    Scale("motivation", "Motivation", "Très basse", "Très haute"),
)

private val symptomLabels = listOf(
    WarningSymptom.CHEST_PAIN to "Douleur à la poitrine",
    WarningSymptom.DIZZINESS to "Étourdissements, malaise",
    WarningSymptom.UNUSUAL_BREATHLESSNESS to "Essoufflement inhabituel",
    WarningSymptom.PALPITATIONS to "Palpitations",
    WarningSymptom.ACUTE_PAIN to "Douleur aiguë",
    WarningSymptom.ILLNESS_FEVER to "Fièvre, maladie",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckInCard(entry: RecoveryDay?, onSave: (DailyCheckIn, String) -> Unit) {
    val c = entry?.checkIn
    var values by remember {
        mutableStateOf(mapOf("sleep" to c?.sleepQuality, "fatigue" to c?.fatigue, "soreness" to c?.soreness, "energy" to c?.energy, "motivation" to c?.motivation))
    }
    var symptoms by remember { mutableStateOf(c?.symptoms ?: emptySet()) }
    var notes by rememberSaveable { mutableStateOf(entry?.notes.orEmpty()) }
    Card(ContentMaxWidth.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            scales.forEach { s ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(s.label, style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        (1..5).forEach { v ->
                            SegmentedButton(
                                selected = values[s.key] == v,
                                onClick = { values = values + (s.key to v) },
                                shape = SegmentedButtonDefaults.itemShape(v - 1, 5),
                                modifier = Modifier.testTag("checkin_${s.key}_$v").semantics {
                                    contentDescription = "${s.label} : $v sur 5" + when (v) { 1 -> " (${s.low})"; 5 -> " (${s.high})"; else -> "" }
                                },
                                icon = {},
                            ) { Text("$v") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.low, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(s.high, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text("Symptômes inhabituels aujourd'hui ?", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                symptomLabels.forEach { (s, label) ->
                    FilterChip(
                        selected = s in symptoms,
                        onClick = { symptoms = if (s in symptoms) symptoms - s else symptoms + s },
                        label = { Text(label) },
                        modifier = Modifier.testTag("symptom_${s.name}"),
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Remarques (facultatif, chiffrées)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("checkin_notes"),
            )
            Button(
                onClick = {
                    onSave(
                        DailyCheckIn(values["sleep"], values["fatigue"], values["soreness"], values["energy"], values["motivation"], symptoms),
                        notes,
                    )
                },
                enabled = values.values.any { it != null } || symptoms.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().testTag("checkin_save"),
            ) { Text(if (c == null) "Enregistrer mon ressenti" else "Mettre à jour mon ressenti") }
        }
    }
}

@Composable
private fun HealthConnectCard(
    state: HealthState,
    onConnect: () -> Unit,
    onRequestPermissions: () -> Unit,
    onSync: () -> Unit,
    onDisconnect: () -> Unit,
    onInstall: () -> Unit,
) {
    Card(ContentMaxWidth.fillMaxWidth().testTag("health_card")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Facultatif : FitCoach peut lire votre fréquence cardiaque au repos et votre sommeil enregistrés par " +
                    "votre montre ou vos applications de santé. Lecture seule, sur cet appareil uniquement ; rien n'est " +
                    "envoyé ailleurs ni écrit dans Health Connect.",
                style = MaterialTheme.typography.bodyMedium,
            )
            when {
                state.availability == HealthAvailability.NOT_SUPPORTED -> Text(
                    "Health Connect n'est pas disponible sur cet appareil. Vous pouvez saisir votre ressenti manuellement.",
                    modifier = Modifier.testTag("health_unsupported"),
                )
                state.availability == HealthAvailability.NEEDS_INSTALL -> {
                    Text("L'application Health Connect doit être installée ou mise à jour.")
                    OutlinedButton(onClick = onInstall, modifier = Modifier.fillMaxWidth().testTag("health_install")) { Text("Installer Health Connect") }
                }
                !state.consent -> Button(onClick = onConnect, modifier = Modifier.fillMaxWidth().testTag("health_connect")) {
                    Text("J'accepte : connecter Health Connect")
                }
                !state.permissionsGranted -> {
                    Text("Consentement donné, mais aucune autorisation accordée dans Health Connect.")
                    Button(onClick = onRequestPermissions, modifier = Modifier.fillMaxWidth().testTag("health_permissions")) { Text("Accorder les autorisations") }
                    OutlinedButton(onClick = onDisconnect, modifier = Modifier.fillMaxWidth().testTag("health_disconnect")) { Text("Retirer mon consentement") }
                }
                else -> {
                    Text("Connecté : FC au repos et sommeil des 30 derniers jours.", modifier = Modifier.testTag("health_connected"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onSync, enabled = !state.syncing, modifier = Modifier.weight(1f).testTag("health_sync")) {
                            Text(if (state.syncing) "Lecture…" else "Actualiser")
                        }
                        OutlinedButton(onClick = onDisconnect, modifier = Modifier.weight(1f).testTag("health_disconnect")) { Text("Déconnecter") }
                    }
                    Text(
                        "Déconnecter retire les autorisations et supprime les mesures importées (votre ressenti est conservé).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("health_message")) }
        }
    }
}

@Composable
private fun Disclaimer() {
    Text(
        "Ces indicateurs servent à ajuster l'entraînement ; ils ne constituent pas un diagnostic médical. " +
            "En cas de douleur thoracique, de malaise ou de difficulté à respirer, cessez l'effort et appelez le 911.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = ContentMaxWidth.fillMaxWidth().testTag("recovery_disclaimer"),
    )
}

