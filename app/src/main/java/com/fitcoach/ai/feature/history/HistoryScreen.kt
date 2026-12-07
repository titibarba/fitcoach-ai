package com.fitcoach.ai.feature.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.data.repository.HistoryEntry
import com.fitcoach.ai.core.designsystem.component.BigSecondaryButton
import com.fitcoach.ai.core.designsystem.component.SectionHeader
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import com.fitcoach.ai.ui.formatKgValue
import com.fitcoach.ai.ui.formatSeconds
import com.fitcoach.ai.ui.longLabel
import com.fitcoach.ai.ui.monthTitle
import com.fitcoach.ai.ui.plural

@Composable
fun HistoryScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FitCoachScreen(title = "Historique", screenTag = Routes.HISTORY, onBack = onBack) {
        when {
            state.loading -> item { CircularProgressIndicator() }
            state.entries.isEmpty() -> item {
                Column(ContentMaxWidth.fillMaxWidth().testTag("history_empty"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Aucune séance enregistrée pour l'instant.", style = MaterialTheme.typography.titleMedium)
                    Text("Vos séances apparaîtront ici dès que vous en terminerez une.")
                    BigSecondaryButton("Mon programme", onClick = { onNavigate(Routes.PROGRAM) }, icon = Icons.Filled.FitnessCenter)
                }
            }
            else -> {
                item {
                    BigSecondaryButton("Voir les statistiques", onClick = { onNavigate(Routes.STATS) },
                        icon = Icons.AutoMirrored.Filled.ShowChart, modifier = ContentMaxWidth.fillMaxWidth().testTag("history_open_stats"))
                }
                state.entries.groupBy { it.date.withDayOfMonth(1) }.forEach { (month, entries) ->
                    item(key = "m$month") { SectionHeader("${monthTitle(month)} · ${plural(entries.count { !it.abandoned }, "séance")}", ContentMaxWidth.fillMaxWidth()) }
                    entries.forEach { e ->
                        item(key = e.sessionId) { HistoryCard(e, onClick = { onNavigate(Routes.historyDetail(e.sessionId)) }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(e: HistoryEntry, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = ContentMaxWidth.fillMaxWidth().testTag("history_${e.sessionId}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(e.date.longLabel(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(e.title + if (e.abandoned) " · abandonnée" else "", style = MaterialTheme.typography.titleMedium)
                Text(
                    buildList {
                        add(formatSeconds(e.activeSec))
                        add(plural(e.completedSets, "série"))
                        if (e.volumeKg > 0) add(formatKgValue(e.volumeKg))
                        e.perceivedEffort?.let { add("effort $it/10") }
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (e.notes.isNotBlank()) {
                    Text("« ${e.notes.take(80)} »", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.size(8.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
fun HistoryDetailScreen(onBack: () -> Unit, onOpenExercise: (String) -> Unit, viewModel: HistoryDetailViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val e = state.entry
    FitCoachScreen(title = e?.title ?: "Séance", screenTag = "history_detail", onBack = onBack) {
        when {
            state.loading -> item { CircularProgressIndicator() }
            e == null -> item { Text("Séance introuvable.") }
            else -> {
                item {
                    Card(ContentMaxWidth.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(e.date.longLabel(), style = MaterialTheme.typography.titleMedium)
                            Text("Durée active : ${formatSeconds(e.activeSec)}", modifier = Modifier.testTag("detail_duration"))
                            Text("${plural(e.completedSets, "série réalisée", "séries réalisées")} · ${plural(e.exerciseCount, "exercice")}")
                            if (e.volumeKg > 0) Text("Volume : ${formatKgValue(e.volumeKg)}")
                            e.perceivedEffort?.let { Text("Effort global : $it/10") }
                            if (e.abandoned) Text("Séance abandonnée", color = MaterialTheme.colorScheme.error)
                            if (e.notes.isNotBlank()) Text("Commentaire : ${e.notes}", modifier = Modifier.testTag("detail_notes"))
                        }
                    }
                }
                e.sets.groupBy { it.exerciseOrder }.toSortedMap().forEach { (order, sets) ->
                    val id = sets.first().exerciseId
                    item(key = "ex$order") {
                        Card(onClick = { onOpenExercise(id) }, modifier = ContentMaxWidth.fillMaxWidth().testTag("detail_exercise_$order")) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(state.names[id] ?: id, style = MaterialTheme.typography.titleMedium)
                                sets.forEach { s ->
                                    val text = when {
                                        s.skipped -> "Série ${s.setNumber} : passée"
                                        s.durationSec != null -> "Série ${s.setNumber} : ${formatSeconds(s.durationSec!!)}"
                                        else -> "Série ${s.setNumber} : ${s.reps ?: 0} rép." + (s.weightKg?.let { " × ${formatKgValue(it)}" } ?: "")
                                    } + (s.rpe?.let { " · effort $it/10" } ?: "") +
                                        (if (s.painReported) " · douleur signalée" else "") +
                                        (if (s.techniqueDoubt) " · technique incertaine" else "")
                                    Text(text, style = MaterialTheme.typography.bodyMedium,
                                        color = if (s.painReported) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
