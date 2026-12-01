package com.fitcoach.ai.feature.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.data.repository.WorkoutSummary
import com.fitcoach.ai.core.designsystem.component.BigPrimaryButton
import com.fitcoach.ai.core.designsystem.component.BigSecondaryButton
import com.fitcoach.ai.core.engine.RecordType
import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.feature.library.MuscleMap
import com.fitcoach.ai.feature.profile.form.Stepper
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import com.fitcoach.ai.ui.doseLabel
import com.fitcoach.ai.ui.formatSeconds
import com.fitcoach.ai.ui.label
import com.fitcoach.ai.ui.longLabel

fun formatClock(totalSec: Int): String {
    val h = totalSec / 3600; val m = (totalSec % 3600) / 60; val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

private fun formatKg(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(v).replace('.', ',')

private enum class WorkoutDialog { REPLACE, PAIN }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutScreen(
    keepScreenOn: Boolean,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    viewModel: WorkoutViewModel = hiltViewModel(),
) {
    val view = LocalView.current
    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<WorkoutDialog?>(null) }
    var showInstructions by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }

    when (dialog) {
        WorkoutDialog.REPLACE -> ReplaceDialog(state.alternatives, onPick = { dialog = null; viewModel.replace(it) }, onDismiss = { dialog = null })
        WorkoutDialog.PAIN -> PainDialog(
            hasEasier = state.alternatives.any { it.id == state.exercise?.easierVariant?.exerciseId },
            onSkip = { dialog = null; viewModel.painSkip() },
            onEasier = {
                dialog = null
                state.alternatives.firstOrNull { it.id == state.exercise?.easierVariant?.exerciseId }?.let(viewModel::replace)
                viewModel.painContinue()
            },
            onContinue = { dialog = null; viewModel.painContinue() },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }

    val w = state.workout
    FitCoachScreen(
        title = w?.title ?: "Entraînement",
        screenTag = Routes.WORKOUT,
        onBack = onBack,
        actions = {
            if (w != null) {
                IconButton(onClick = viewModel::togglePause, modifier = Modifier.testTag("workout_pause")) {
                    Icon(if (w.paused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = if (w.paused) "Reprendre" else "Pause")
                }
            }
        },
    ) {
        val summary = state.summary
        when {
            summary != null -> item { SummaryPanel(summary, onHome = { viewModel.dismissSummary(); onNavigate(Routes.HOME) }, onProgram = { viewModel.dismissSummary(); onNavigate(Routes.PROGRAM) }) }
            state.loading -> item { CircularProgressIndicator() }
            w == null -> item { StartPanel(state, onStart = viewModel::start, onNavigate = onNavigate) }
            finishing -> item {
                FinishPanel(
                    complete = w.position == null,
                    onFinish = { rpe, notes -> finishing = false; viewModel.finish(rpe, notes) },
                    onAbandon = { finishing = false; viewModel.abandon() },
                    onCancel = { finishing = false },
                )
            }
            else -> {
                val now = state.nowMs
                item {
                    Column(ContentMaxWidth.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            formatClock(w.activeSeconds(now)),
                            style = MaterialTheme.typography.displaySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.testTag("workout_timer"),
                        )
                        LinearProgressIndicator(
                            progress = { com.fitcoach.ai.core.engine.WorkoutProgress.fraction(w.prescription, w.sets) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                        w.position?.let {
                            Text("Exercice ${it.exerciseIndex + 1} sur ${w.prescription.exercises.size}",
                                style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp).testTag("workout_progress"))
                        }
                    }
                }
                if (w.paused) {
                    item {
                        Card(ContentMaxWidth.fillMaxWidth().testTag("workout_paused"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Séance en pause", style = MaterialTheme.typography.titleLarge)
                                Text("Le chronomètre et le repos sont arrêtés. Votre progression est enregistrée.")
                                BigPrimaryButton("Reprendre", onClick = viewModel::togglePause, icon = Icons.Filled.PlayArrow,
                                    modifier = Modifier.testTag("workout_resume"))
                            }
                        }
                    }
                }
                val rest = w.restRemaining(now)
                if (rest > 0 && w.current != null) {
                    item { RestCard(rest, paused = w.paused, onExtend = viewModel::extendRest, onSkip = viewModel::skipRest) }
                }
                val current = w.current
                if (current == null) {
                    item {
                        Card(ContentMaxWidth.fillMaxWidth().testTag("workout_complete"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Séance complète !", style = MaterialTheme.typography.headlineSmall)
                                Text("Indiquez votre ressenti pour adapter les prochaines séances.")
                                BigPrimaryButton("Terminer et enregistrer", onClick = { finishing = true }, icon = Icons.Filled.Check,
                                    modifier = Modifier.testTag("workout_finish_complete"))
                            }
                        }
                    }
                } else {
                    val pos = w.position!!
                    item {
                        Card(ContentMaxWidth.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(current.block.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(current.nameFr, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("workout_exercise_name"))
                                state.exercise?.let { MuscleMap(it.primaryMuscle, it.secondaryMuscles, Modifier.widthIn(max = 200.dp).align(Alignment.CenterHorizontally)) }
                                Text(
                                    "Série ${pos.setNumber} sur ${current.sets}" + (current.perSide.takeIf { it }?.let { " · par côté" } ?: ""),
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.testTag("workout_set_label"),
                                )
                                Text("Objectif : ${current.doseLabel()}", style = MaterialTheme.typography.bodyLarge)
                                current.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                state.recommendation?.let { rec ->
                                    Text(rec.reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.testTag("workout_recommendation"))
                                }
                                if (state.draft.painPending) {
                                    Text("Douleur signalée : charge réduite, arrêtez si elle persiste.", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    item { SetInputs(state, viewModel) }
                    item {
                        BigPrimaryButton(
                            if (pos.setNumber < current.sets) "Valider la série" else "Valider la dernière série",
                            onClick = viewModel::validateSet,
                            icon = Icons.Filled.Check,
                            enabled = !w.paused,
                            modifier = ContentMaxWidth.testTag("workout_validate"),
                        )
                    }
                    item {
                        FlowRow(ContentMaxWidth.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = viewModel::skipExercise, modifier = Modifier.heightIn(min = 48.dp).testTag("workout_skip")) {
                                Icon(Icons.Filled.SkipNext, contentDescription = null); Text(" Passer")
                            }
                            OutlinedButton(onClick = { dialog = WorkoutDialog.REPLACE }, enabled = state.alternatives.isNotEmpty(),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("workout_replace")) {
                                Icon(Icons.Filled.SwapHoriz, contentDescription = null); Text(" Remplacer")
                            }
                            OutlinedButton(onClick = { dialog = WorkoutDialog.PAIN }, modifier = Modifier.heightIn(min = 48.dp).testTag("workout_pain")) {
                                Icon(Icons.Filled.WarningAmber, contentDescription = null); Text(" Douleur")
                            }
                            OutlinedButton(onClick = { showInstructions = !showInstructions }, modifier = Modifier.heightIn(min = 48.dp).testTag("workout_instructions")) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null); Text(" Instructions")
                            }
                        }
                    }
                    if (showInstructions) {
                        state.exercise?.instructions?.forEachIndexed { i, step ->
                            item { Text("${i + 1}. $step", style = MaterialTheme.typography.bodyLarge, modifier = ContentMaxWidth.fillMaxWidth()) }
                        }
                    }
                    w.prescription.exercises.getOrNull(pos.exerciseIndex + 1)?.let { next ->
                        item {
                            Text("Ensuite : ${next.nameFr} · ${next.doseLabel()}", style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = ContentMaxWidth.fillMaxWidth())
                        }
                    }
                    item {
                        TextButton(onClick = { finishing = true }, modifier = ContentMaxWidth.testTag("workout_finish")) {
                            Text("Terminer la séance maintenant")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetInputs(state: WorkoutUiState, vm: WorkoutViewModel) {
    val d = state.draft
    Card(ContentMaxWidth.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.timed) {
                Text("Durée réalisée", style = MaterialTheme.typography.titleMedium)
                Stepper(value = d.durationSec, range = 5..7200, onValueChange = { vm.setDuration(if (it > d.durationSec) d.durationSec + 5 else d.durationSec - 5) },
                    unit = "s", tag = "input_duration")
            } else {
                Text("Répétitions réalisées", style = MaterialTheme.typography.titleMedium)
                Stepper(value = d.reps, range = 0..200, onValueChange = vm::setReps, unit = "rép.", tag = "input_reps")
            }
            if (state.loaded) {
                Text("Charge", style = MaterialTheme.typography.titleMedium)
                val step = state.weightStep
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = { vm.setWeight(((d.weightKg ?: 0.0) - step).coerceAtLeast(0.0)) },
                        modifier = Modifier.size(52.dp).testTag("input_weight_minus"),
                    ) { Text("−", fontSize = 24.sp) }
                    Text(
                        d.weightKg?.let { "${formatKg(it)} kg" } ?: "— kg",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.testTag("input_weight_value"),
                    )
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = { vm.setWeight((d.weightKg ?: 0.0) + step) },
                        modifier = Modifier.size(52.dp).testTag("input_weight_plus"),
                    ) { Text("+", fontSize = 24.sp) }
                }
                if (d.weightKg == null) {
                    Text("Première fois : choisissez une charge qui laisse 2 à 3 répétitions en réserve.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            Text("Effort ressenti (facultatif)", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (5..10).forEach { r ->
                    FilterChip(selected = d.rpe == r, onClick = { vm.setRpe(if (d.rpe == r) null else r) }, label = { Text("$r") },
                        modifier = Modifier.testTag("rpe_$r"))
                }
            }
            Text("5 = facile · 8 = 2 répétitions en réserve · 10 = effort maximal", style = MaterialTheme.typography.bodySmall)
            FilterChip(selected = d.techniqueDoubt, onClick = vm::toggleTechniqueDoubt, label = { Text("Technique incertaine") },
                modifier = Modifier.testTag("technique_doubt"))
        }
    }
}

@Composable
private fun RestCard(remaining: Int, paused: Boolean, onExtend: () -> Unit, onSkip: () -> Unit) {
    Card(ContentMaxWidth.fillMaxWidth().testTag("rest_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (paused) "Repos (en pause)" else "Récupération", style = MaterialTheme.typography.titleMedium)
            Text(formatClock(remaining), style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace),
                modifier = Modifier.testTag("rest_timer"))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onExtend, modifier = Modifier.heightIn(min = 52.dp).testTag("rest_extend")) { Text("+30 s") }
                androidx.compose.material3.Button(onClick = onSkip, modifier = Modifier.heightIn(min = 52.dp).testTag("rest_skip")) { Text("Passer le repos") }
            }
        }
    }
}

@Composable
private fun StartPanel(state: WorkoutUiState, onStart: (Long) -> Unit, onNavigate: (String) -> Unit) {
    val s = state.todaySession
    Card(ContentMaxWidth.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (s != null) {
                Text("Prochaine séance", style = MaterialTheme.typography.labelLarge)
                Text(s.prescription.title, style = MaterialTheme.typography.headlineSmall)
                Text("${s.date.longLabel()} · ${s.prescription.plannedMinutes} min · ${s.prescription.exercises.size} exercices")
                BigPrimaryButton("Démarrer la séance", onClick = { onStart(s.id) }, icon = Icons.Filled.PlayArrow,
                    modifier = Modifier.testTag("workout_start"))
            } else {
                Text("Aucune séance prévue", style = MaterialTheme.typography.titleLarge)
                Text("Générez votre programme pour commencer.")
                BigSecondaryButton("Mon programme", onClick = { onNavigate(Routes.PROGRAM) }, modifier = Modifier.testTag("workout_open_program"))
            }
        }
    }
}

@Composable
private fun SummaryPanel(summary: WorkoutSummary, onHome: () -> Unit, onProgram: () -> Unit) {
    Card(ContentMaxWidth.fillMaxWidth().testTag("workout_summary"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(40.dp))
            Text("Séance enregistrée", style = MaterialTheme.typography.headlineSmall)
            Text("Durée active : ${formatSeconds(summary.activeSec).replace(" s", " s")}", modifier = Modifier.testTag("summary_duration"))
            Text("Séries réalisées : ${summary.completedSets}" + if (summary.skippedSets > 0) " (${summary.skippedSets} passées)" else "",
                modifier = Modifier.testTag("summary_sets"))
            if (summary.volumeKg > 0) Text("Volume soulevé : ${formatKg(summary.volumeKg)} kg")
            if (summary.newRecords.isNotEmpty()) {
                Text("Nouveaux records :", style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("summary_records"))
                summary.newRecords.forEach { r ->
                    val what = when (r.type) {
                        RecordType.MAX_WEIGHT -> "charge maximale ${formatKg(r.value)} kg"
                        RecordType.ESTIMATED_1RM -> "1RM estimé ${formatKg(r.value)} kg"
                        RecordType.MAX_REPS -> "${r.value.toInt()} répétitions"
                        RecordType.LONGEST_DURATION -> formatSeconds(r.value.toInt())
                    }
                    Text("• ${r.exerciseId.replace('_', ' ')} : $what")
                }
            }
            BigPrimaryButton("Retour à l'accueil", onClick = onHome, modifier = Modifier.testTag("summary_home"))
            BigSecondaryButton("Voir mon programme", onClick = onProgram)
        }
    }
}

@Composable
private fun ReplaceDialog(alternatives: List<Exercise>, onPick: (Exercise) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remplacer par…") },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                items(alternatives, key = { it.id }) { e ->
                    TextButton(onClick = { onPick(e) }, modifier = Modifier.fillMaxWidth().testTag("replace_${e.id}")) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(e.nameFr, style = MaterialTheme.typography.titleSmall)
                            Text(if (e.equipment.isEmpty()) "Sans matériel" else e.equipment.sorted().joinToString(", ") { it.label },
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun PainDialog(hasEasier: Boolean, onSkip: () -> Unit, onEasier: () -> Unit, onContinue: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.WarningAmber, contentDescription = null) },
        title = { Text("Douleur signalée") },
        text = {
            Text(
                "Arrêtez l'exercice si la douleur est vive, inhabituelle ou augmente. Aucune charge ne sera augmentée " +
                    "pour cet exercice. Si la douleur persiste, consultez un professionnel de la santé.",
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onSkip, modifier = Modifier.testTag("pain_skip")) { Text("Arrêter cet exercice") }
                if (hasEasier) TextButton(onClick = onEasier, modifier = Modifier.testTag("pain_easier")) { Text("Passer à la variante plus facile") }
                TextButton(onClick = onContinue, modifier = Modifier.testTag("pain_continue")) { Text("Gêne légère : continuer prudemment") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

/** Fin de séance intégrée à l'écran (pas de fenêtre) : grands boutons, commentaire facultatif. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FinishPanel(complete: Boolean, onFinish: (Int?, String) -> Unit, onAbandon: () -> Unit, onCancel: () -> Unit) {
    var rpe by remember { mutableStateOf<Int?>(null) }
    var notes by remember { mutableStateOf("") }
    Card(ContentMaxWidth.fillMaxWidth().testTag("finish_panel"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (complete) "Bravo ! Comment était la séance ?" else "Terminer la séance ?", style = MaterialTheme.typography.headlineSmall)
            Text("Effort global (1 = très facile, 10 = maximal)", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..10).forEach { r ->
                    FilterChip(selected = rpe == r, onClick = { rpe = r }, label = { Text("$r") }, modifier = Modifier.testTag("finish_rpe_$r"))
                }
            }
            OutlinedTextField(value = notes, onValueChange = { notes = it.take(1000) }, label = { Text("Commentaire (facultatif)") },
                modifier = Modifier.fillMaxWidth().testTag("finish_notes"), minLines = 2)
            if (!complete) Text("Les séries non réalisées ne seront pas comptées.", style = MaterialTheme.typography.bodySmall)
            BigPrimaryButton("Enregistrer la séance", onClick = { onFinish(rpe, notes) }, icon = Icons.Filled.Check,
                modifier = Modifier.testTag("finish_confirm"))
            BigSecondaryButton("Continuer la séance", onClick = onCancel, modifier = Modifier.testTag("finish_cancel"))
            TextButton(onClick = onAbandon, modifier = Modifier.fillMaxWidth().testTag("finish_abandon")) {
                Text("Abandonner sans enregistrer la séance comme réalisée", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
