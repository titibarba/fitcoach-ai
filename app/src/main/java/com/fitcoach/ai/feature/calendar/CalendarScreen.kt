package com.fitcoach.ai.feature.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.designsystem.component.BigSecondaryButton
import com.fitcoach.ai.feature.program.CalendarDay
import com.fitcoach.ai.feature.program.CalendarViewModel
import com.fitcoach.ai.feature.session.SessionCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import com.fitcoach.ai.ui.longLabel
import com.fitcoach.ai.ui.shortLabel

@Composable
fun CalendarScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: CalendarViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FitCoachScreen(title = "Calendrier", screenTag = Routes.CALENDAR, onBack = onBack) {
        item {
            Row(ContentMaxWidth.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = viewModel::previousWeek, modifier = Modifier.testTag("calendar_prev")) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Semaine précédente")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Semaine du ${state.weekStart.shortLabel()} au ${state.weekStart.plusDays(6).shortLabel()}",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("calendar_week_label"),
                    )
                    state.planWeek?.let { Text("Semaine $it du programme", style = MaterialTheme.typography.bodySmall) }
                }
                IconButton(onClick = viewModel::nextWeek, modifier = Modifier.testTag("calendar_next")) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Semaine suivante")
                }
            }
        }
        item {
            TextButton(onClick = viewModel::thisWeek, modifier = ContentMaxWidth.testTag("calendar_today")) { Text("Revenir à cette semaine") }
        }
        when {
            state.loading -> item { CircularProgressIndicator() }
            !state.hasPlan -> item {
                Column(ContentMaxWidth.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Aucun programme actif : générez-le depuis l'écran Programme.", modifier = Modifier.testTag("calendar_no_plan"))
                    BigSecondaryButton("Mon programme", onClick = { onNavigate(Routes.PROGRAM) }, icon = Icons.Filled.FitnessCenter,
                        modifier = Modifier.testTag("calendar_open_program"))
                }
            }
            else -> state.days.forEach { day -> item(key = day.date.toEpochDay()) { DayRow(day, onNavigate) } }
        }
        item {
            Text(
                "Les jours sans séance sont des jours de récupération. Nous gardons volontairement de la marge pour les imprévus.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = ContentMaxWidth.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DayRow(day: CalendarDay, onNavigate: (String) -> Unit) {
    Column(ContentMaxWidth.fillMaxWidth().testTag("day_${day.date.toEpochDay()}"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            day.date.longLabel() + if (day.isToday) " · aujourd'hui" else "",
            style = MaterialTheme.typography.labelLarge,
            color = if (day.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (day.sessions.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (day.available) "Repos · récupération" else "Repos · non disponible",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        } else {
            day.sessions.forEach { s ->
                SessionCard(s, onClick = { onNavigate(Routes.sessionDetail(s.id)) }, showDate = false,
                    highlight = day.isToday, modifier = Modifier.testTag("calendar_session_${s.id}"))
            }
        }
    }
}
