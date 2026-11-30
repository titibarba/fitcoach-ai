package com.fitcoach.ai.feature.program

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.designsystem.component.BigPrimaryButton
import com.fitcoach.ai.core.designsystem.component.BigSecondaryButton
import com.fitcoach.ai.core.designsystem.component.SectionHeader
import com.fitcoach.ai.core.designsystem.theme.TrainingColors
import com.fitcoach.ai.core.data.repository.ActivePlan
import com.fitcoach.ai.feature.session.SessionCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import com.fitcoach.ai.ui.label
import com.fitcoach.ai.ui.shortLabel
import java.time.DayOfWeek
import kotlin.math.roundToInt

@Composable
fun ProgramScreen(onNavigate: (String) -> Unit, viewModel: ProgramViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmRegenerate by remember { mutableStateOf(false) }
    if (confirmRegenerate) {
        AlertDialog(
            onDismissRequest = { confirmRegenerate = false },
            title = { Text("Régénérer le programme ?") },
            text = { Text("Les séances à venir seront remplacées par un nouveau bloc de 4 semaines basé sur votre profil actuel. L'historique est conservé.") },
            confirmButton = {
                TextButton(onClick = { confirmRegenerate = false; viewModel.generate() }, modifier = Modifier.testTag("confirm_regenerate")) { Text("Régénérer") }
            },
            dismissButton = { TextButton(onClick = { confirmRegenerate = false }) { Text("Annuler") } },
        )
    }
    FitCoachScreen(title = "Mon programme", screenTag = Routes.PROGRAM) {
        val plan = state.plan
        when {
            state.loading || state.generating -> item { CircularProgressIndicator(Modifier.testTag("program_loading")) }
            plan == null -> item {
                EmptyPlan(
                    hasProfile = state.hasProfile,
                    onGenerate = viewModel::generate,
                    onConfigure = { onNavigate(Routes.PROFILE) },
                )
            }
            else -> {
                if (state.profileChanged || state.finished) {
                    item {
                        Card(
                            ContentMaxWidth.fillMaxWidth().testTag("program_update_banner"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    if (state.finished) "Bloc terminé : bravo ! Générez le bloc suivant."
                                    else "Votre profil a changé depuis la création de ce programme.",
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                BigPrimaryButton(
                                    if (state.finished) "Générer le bloc suivant" else "Mettre à jour le programme",
                                    onClick = viewModel::generate,
                                    icon = Icons.Filled.Refresh,
                                    modifier = Modifier.testTag("program_update"),
                                )
                            }
                        }
                    }
                }
                item { PlanSummary(plan, state.currentWeek) }
                val next = plan.nextSession(state.today)
                if (next != null) {
                    item { SectionHeader("Prochaine séance", ContentMaxWidth.fillMaxWidth()) }
                    item {
                        SessionCard(next, onClick = { onNavigate(Routes.sessionDetail(next.id)) },
                            modifier = ContentMaxWidth.testTag("program_next_session"), highlight = true)
                    }
                }
                item { SectionHeader("Cette semaine", ContentMaxWidth.fillMaxWidth()) }
                val week = state.thisWeek
                if (week.isEmpty()) {
                    item { Text("Aucune séance cette semaine.", modifier = ContentMaxWidth.fillMaxWidth()) }
                }
                week.forEach { s ->
                    item(key = s.id) {
                        SessionCard(s, onClick = { onNavigate(Routes.sessionDetail(s.id)) }, modifier = ContentMaxWidth.testTag("session_${s.id}"))
                    }
                }
                item {
                    BigSecondaryButton("Voir le calendrier", onClick = { onNavigate(Routes.CALENDAR) }, icon = Icons.Filled.CalendarMonth,
                        modifier = ContentMaxWidth.fillMaxWidth().testTag("program_open_calendar"))
                }
                item {
                    TextButton(onClick = { confirmRegenerate = true }, modifier = Modifier.testTag("program_regenerate")) {
                        Text("Régénérer le programme")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPlan(hasProfile: Boolean, onGenerate: () -> Unit, onConfigure: () -> Unit) {
    Card(ContentMaxWidth.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Aucun programme actif", style = MaterialTheme.typography.titleLarge)
            Text(
                "Le programme est construit à partir de votre profil : objectifs, disponibilités, durée des séances, " +
                    "matériel et limitations. Il fonctionne entièrement hors ligne.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (hasProfile) {
                BigPrimaryButton("Générer mon programme", onClick = onGenerate, icon = Icons.Filled.AutoAwesome,
                    modifier = Modifier.testTag("program_generate"))
            } else {
                BigPrimaryButton("Compléter mon profil", onClick = onConfigure)
            }
        }
    }
}

@Composable
private fun PlanSummary(plan: ActivePlan, currentWeek: Int?) {
    Card(ContentMaxWidth.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(plan.name, style = MaterialTheme.typography.titleLarge)
            Text(
                buildString {
                    if (currentWeek != null) append("Semaine $currentWeek sur ${plan.weeks} · ")
                    append("du ${plan.startDate.shortLabel()} au ${plan.endDate.shortLabel()}")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("program_week"),
            )
            if (currentWeek != null && currentWeek == plan.parameters?.deloadWeek) {
                Text("Semaine allégée : on récupère pour mieux progresser ensuite.", style = MaterialTheme.typography.bodyMedium)
            }
            plan.parameters?.let { p ->
                MixBar(p.strengthShare, p.cardioShare, p.mobilityShare)
                Text(
                    "Jours d'entraînement : " + p.trainingDays.mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }
                        .joinToString(", ") { it.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.CANADA_FRENCH) },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Séances : " + p.weeklyFocus.joinToString(" · ") { it.label },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MixBar(strength: Double, cardio: Double, mobility: Double) {
    val parts = listOf(
        Triple("Musculation", strength, TrainingColors.Strength),
        Triple("Cardio", cardio, TrainingColors.Cardio),
        Triple("Mobilité", mobility, TrainingColors.Mobility),
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
            parts.forEach { (_, share, color) ->
                if (share > 0.005) Box(Modifier.weight(share.toFloat()).height(10.dp).background(color))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            parts.forEach { (label, share, color) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(color, CircleShape))
                    Text(" $label ${(share * 100).roundToInt()} %", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

