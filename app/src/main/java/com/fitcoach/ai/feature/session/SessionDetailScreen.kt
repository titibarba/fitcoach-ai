package com.fitcoach.ai.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.PlayArrow
import com.fitcoach.ai.core.designsystem.component.BigPrimaryButton
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.core.designsystem.component.BigSecondaryButton
import com.fitcoach.ai.core.designsystem.component.SectionHeader
import com.fitcoach.ai.core.engine.Readiness
import com.fitcoach.ai.core.engine.SessionBlock
import com.fitcoach.ai.core.model.SessionDuration
import com.fitcoach.ai.feature.program.SessionDetailViewModel
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import com.fitcoach.ai.ui.doseLabel
import com.fitcoach.ai.ui.label
import com.fitcoach.ai.ui.longLabel
import java.time.LocalDate

private enum class Dialog { MOVE, DURATION, FATIGUE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionDetailScreen(
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenWorkout: () -> Unit,
    viewModel: SessionDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<Dialog?>(null) }
    val session = state.session

    when (dialog) {
        Dialog.MOVE -> MoveDialog(state.moveOptions, onPick = { dialog = null; viewModel.move(it) }, onDismiss = { dialog = null })
        Dialog.DURATION -> DurationDialog(session?.prescription?.plannedMinutes, onPick = { dialog = null; viewModel.adaptDuration(it) }, onDismiss = { dialog = null })
        Dialog.FATIGUE -> FatigueDialog(onPick = { dialog = null; viewModel.reportReadiness(it) }, onDismiss = { dialog = null })
        null -> Unit
    }

    // Après une action (bas de l'écran), remonter pour afficher le message de confirmation.
    val listState = rememberLazyListState()
    LaunchedEffect(state.message) { if (state.message != null) listState.animateScrollToItem(0) }

    FitCoachScreen(title = session?.prescription?.title ?: "Séance", screenTag = "session_detail", onBack = onBack, listState = listState) {
        if (state.loading) { item { CircularProgressIndicator() }; return@FitCoachScreen }
        if (session == null) { item { Text("Séance introuvable.") }; return@FitCoachScreen }
        val p = session.prescription
        item {
            Card(ContentMaxWidth.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(session.date.longLabel(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("session_date"))
                    session.movedFrom?.let { Text("Déplacée depuis le ${it.longLabel().lowercase()}", style = MaterialTheme.typography.bodySmall) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = {}, label = { Text(p.focus.label) })
                        AssistChip(onClick = {}, label = { Text("${p.plannedMinutes} min (≈ ${p.estimatedMinutes})") }, modifier = Modifier.testTag("session_minutes"))
                        AssistChip(onClick = {}, label = { Text(p.intensity.label) })
                        AssistChip(onClick = {}, label = { Text(session.status.label) }, modifier = Modifier.testTag("session_status"))
                    }
                    p.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        if (session.status == ScheduleStatus.PLANNED || state.thisWorkoutInProgress) {
            item {
                if (state.otherWorkoutInProgress) {
                    BigSecondaryButton("Une autre séance est en cours : la reprendre", onClick = onOpenWorkout,
                        icon = Icons.Filled.PlayArrow, modifier = ContentMaxWidth.fillMaxWidth().testTag("action_resume_other"))
                } else {
                    BigPrimaryButton(
                        if (state.thisWorkoutInProgress) "Reprendre la séance" else "Démarrer la séance",
                        onClick = { viewModel.start(onOpenWorkout) },
                        icon = Icons.Filled.PlayArrow,
                        modifier = ContentMaxWidth.fillMaxWidth().testTag("action_start"),
                    )
                }
            }
        }
        state.message?.let { msg ->
            item {
                Card(
                    ContentMaxWidth.fillMaxWidth().testTag("session_message"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (state.stopAdvice) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                    ),
                ) { Text(msg, modifier = Modifier.padding(14.dp)) }
            }
        }
        SessionBlock.entries.forEach { block ->
            val exercises = p.block(block)
            if (exercises.isEmpty()) return@forEach
            item { SectionHeader(block.label, ContentMaxWidth.fillMaxWidth()) }
            item {
                Card(ContentMaxWidth.fillMaxWidth()) {
                    exercises.forEachIndexed { i, e ->
                        ListItem(
                            headlineContent = { Text(e.nameFr) },
                            supportingContent = {
                                Column {
                                    Text(e.doseLabel())
                                    e.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                }
                            },
                            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Voir l'exercice") },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .testTag("prescribed_${e.exerciseId}")
                                .clickable { onOpenExercise(e.exerciseId) },
                        )
                        if (i < exercises.lastIndex) HorizontalDivider()
                    }
                }
            }
        }
        if (session.status != ScheduleStatus.DONE) {
            item { SectionHeader("Adapter la séance", ContentMaxWidth.fillMaxWidth()) }
            item {
                Column(ContentMaxWidth.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigSecondaryButton("Je n'ai pas le temps prévu", onClick = { dialog = Dialog.DURATION }, icon = Icons.Filled.Timer,
                        modifier = Modifier.testTag("action_duration"))
                    BigSecondaryButton("Je suis fatigué", onClick = { dialog = Dialog.FATIGUE }, icon = Icons.Filled.Bedtime,
                        modifier = Modifier.testTag("action_fatigue"))
                    BigSecondaryButton("Déplacer la séance", onClick = { dialog = Dialog.MOVE }, icon = Icons.Filled.EventRepeat,
                        modifier = Modifier.testTag("action_move"))
                    if (session.status == ScheduleStatus.SKIPPED) {
                        OutlinedButton(onClick = viewModel::restore, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("action_restore")) { Text("Rétablir la séance") }
                    } else {
                        OutlinedButton(onClick = viewModel::skip, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("action_skip")) { Text("Sauter cette séance") }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveDialog(options: List<Pair<LocalDate, Boolean>>, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Déplacer vers…") },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(options) { (date, free) ->
                    TextButton(
                        onClick = { onPick(date) },
                        enabled = free,
                        modifier = Modifier.fillMaxWidth().testTag("move_day_${date.toEpochDay()}"),
                    ) { Text(date.longLabel() + if (!free) " (séance prévue)" else "") }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DurationDialog(current: Int?, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Temps disponible") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("La séance sera reconstruite pour tenir dans ce temps, en gardant son objectif.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SessionDuration.entries.forEach { d ->
                        FilterChip(selected = d.minutes == current, onClick = { onPick(d.minutes) }, label = { Text(d.label) },
                            modifier = Modifier.testTag("duration_${d.minutes}"))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun FatigueDialog(onPick: (Readiness) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Comment vous sentez-vous ?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onPick(Readiness.MODERATE) }, modifier = Modifier.fillMaxWidth().testTag("fatigue_moderate")) {
                    Text("Un peu fatigué : alléger la séance")
                }
                TextButton(onClick = { onPick(Readiness.POOR) }, modifier = Modifier.fillMaxWidth().testTag("fatigue_poor")) {
                    Text("Très fatigué : récupération active")
                }
                TextButton(onClick = { onPick(Readiness.STOP) }, modifier = Modifier.fillMaxWidth().testTag("fatigue_symptom")) {
                    Text("Symptôme inhabituel (douleur thoracique, malaise, essoufflement anormal, fièvre…)", color = MaterialTheme.colorScheme.error)
                }
                Text(
                    "Indicateur d'entraînement seulement, pas un avis médical.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
