package com.fitcoach.ai.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import com.fitcoach.ai.core.designsystem.component.BarChart
import com.fitcoach.ai.core.designsystem.component.ChartEntry
import com.fitcoach.ai.core.designsystem.component.LineChart
import com.fitcoach.ai.core.designsystem.component.SectionHeader
import com.fitcoach.ai.core.designsystem.component.StatCard
import com.fitcoach.ai.core.designsystem.theme.TrainingColors
import com.fitcoach.ai.core.engine.Bucket
import com.fitcoach.ai.core.engine.ChartPoint
import com.fitcoach.ai.core.engine.RecordType
import com.fitcoach.ai.core.engine.StatsPeriod
import com.fitcoach.ai.feature.history.StatsViewModel
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import com.fitcoach.ai.ui.bucketLabels
import com.fitcoach.ai.ui.formatKgValue
import com.fitcoach.ai.ui.formatSeconds
import com.fitcoach.ai.ui.label
import com.fitcoach.ai.ui.longLabel
import com.fitcoach.ai.ui.shortLabel
import kotlin.math.roundToInt

private fun List<ChartPoint>.toEntries(bucket: Bucket) = map {
    val (axis, detail) = bucketLabels(it.start, bucket)
    ChartEntry(axis, detail, it.value)
}

private fun List<ChartPoint>.toDatedEntries() = map { ChartEntry(it.start.shortLabel(), it.start.longLabel(), it.value) }

@Composable
fun StatsScreen(onBack: () -> Unit, viewModel: StatsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FitCoachScreen(title = "Statistiques", screenTag = Routes.STATS, onBack = onBack) {
        item {
            LazyRow(ContentMaxWidth.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StatsPeriod.entries.toList()) { p ->
                    FilterChip(selected = state.period == p, onClick = { viewModel.setPeriod(p) }, label = { Text(p.label) },
                        modifier = Modifier.testTag("period_${p.name}"))
                }
            }
        }
        val stats = state.stats
        if (state.loading || stats == null) { item { CircularProgressIndicator() }; return@FitCoachScreen }
        val p = state.period
        val today = state.today
        val bucket = stats.bucketFor(p)
        val summary = stats.summary(p, today)
        item {
            Column(ContentMaxWidth.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Séances", "${summary.sessions}", Icons.Filled.LocalFireDepartment, TrainingColors.Cardio, Modifier.weight(1f).testTag("stat_sessions"))
                    StatCard("Minutes actives", "${summary.activeMinutes}", Icons.Filled.Timer, TrainingColors.Strength, Modifier.weight(1f).testTag("stat_minutes"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Volume soulevé", formatKgValue(summary.volumeKg).removeSuffix(" kg"), Icons.Filled.FitnessCenter, TrainingColors.Strength,
                        Modifier.weight(1f).testTag("stat_volume"), unit = "kg")
                    StatCard("Séances prévues réalisées", summary.adherencePercent?.let { "$it" } ?: "—", Icons.Filled.TaskAlt, TrainingColors.Mobility,
                        Modifier.weight(1f).testTag("stat_adherence"), unit = summary.adherencePercent?.let { "%" })
                }
                summary.averageEffort?.let {
                    Text("Effort moyen ressenti : ${"%.1f".format(it).replace('.', ',')}/10", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (summary.sessions == 0) {
            item {
                Text(
                    "Aucune séance réalisée sur cette période. Les graphiques se rempliront au fil de vos entraînements.",
                    style = MaterialTheme.typography.bodyMedium, modifier = ContentMaxWidth.fillMaxWidth().testTag("stats_empty"),
                )
            }
        }
        chartCard("Durée d'entraînement", "chart_minutes") {
            BarChart("Minutes actives", stats.activeMinutes(p, today).toEntries(bucket), TrainingColors.Strength, { "${it.roundToInt()} min" }, "chart_minutes")
        }
        chartCard("Nombre de séances", "chart_sessions") {
            BarChart("Séances", stats.sessionCount(p, today).toEntries(bucket), TrainingColors.Cardio, { "${it.roundToInt()} séance(s)" }, "chart_sessions")
        }
        chartCard("Volume d'entraînement", "chart_volume") {
            BarChart("Volume", stats.volume(p, today).toEntries(bucket), TrainingColors.Strength, { formatKgValue(it.roundToInt().toDouble()) }, "chart_volume")
        }
        chartCard("Progression cardiovasculaire (minutes de cardio)", "chart_cardio") {
            BarChart("Cardio", stats.cardioMinutes(p, today).toEntries(bucket), TrainingColors.Cardio, { "${it.roundToInt()} min" }, "chart_cardio")
        }
        item { SectionHeader("Force et charges", ContentMaxWidth.fillMaxWidth()) }
        val exercise = state.selectedExercise
        if (exercise == null) {
            item { Text("Enregistrez des séries avec charge pour suivre votre progression de force.", modifier = ContentMaxWidth.fillMaxWidth()) }
        } else {
            item {
                LazyRow(ContentMaxWidth.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.exercises, key = { it.first }) { (id, name) ->
                        FilterChip(selected = id == exercise, onClick = { viewModel.selectExercise(id) }, label = { Text(name) },
                            modifier = Modifier.testTag("stats_exercise_$id"))
                    }
                }
            }
            chartCard("Progression de la force (1RM estimé)", "chart_strength") {
                LineChart("Force", stats.strengthProgress(exercise, p, today).points.toDatedEntries(), TrainingColors.Strength, ::formatKgValue, "chart_strength")
                Text("Estimation (formule d'Epley) à partir de vos séries de 12 répétitions ou moins, sans les séries douloureuses.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            chartCard("Évolution des charges (charge maximale)", "chart_load") {
                LineChart("Charges", stats.loadProgress(exercise, p, today).points.toDatedEntries(), TrainingColors.Mobility, ::formatKgValue, "chart_load")
            }
        }
        chartCard("Régularité mensuelle (12 derniers mois)", "chart_regularity") {
            BarChart("Régularité", stats.monthlyRegularity(today).toEntries(Bucket.MONTH), TrainingColors.Mobility, { "${it.roundToInt()} séance(s)" }, "chart_regularity")
            Text("Semaines actives consécutives : ${stats.activeWeekStreak(today)}", style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("stats_streak"))
        }
        if (state.records.isNotEmpty()) {
            item { SectionHeader("Records personnels", ContentMaxWidth.fillMaxWidth()) }
            item {
                Card(ContentMaxWidth.fillMaxWidth().testTag("stats_records")) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.records.take(12).forEach { r ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = TrainingColors.Nutrition)
                                Text(
                                    "  ${r.nameFr} : " + when (r.type) {
                                        RecordType.MAX_WEIGHT -> "charge max ${formatKgValue(r.value)}"
                                        RecordType.ESTIMATED_1RM -> "1RM estimé ${formatKgValue(r.value)}"
                                        RecordType.MAX_REPS -> "${r.value.toInt()} répétitions"
                                        RecordType.LONGEST_DURATION -> formatSeconds(r.value.toInt())
                                    } + " · ${r.date.shortLabel()}",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.chartCard(title: String, key: String, content: @Composable () -> Unit) {
    item(key = key) {
        Card(ContentMaxWidth.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                content()
            }
        }
    }
}

