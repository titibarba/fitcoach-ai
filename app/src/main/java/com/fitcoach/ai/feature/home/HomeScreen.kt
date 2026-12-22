package com.fitcoach.ai.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.model.UserProfile
import com.fitcoach.ai.ui.label
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.fitcoach.ai.core.designsystem.component.BigPrimaryButton
import com.fitcoach.ai.core.designsystem.component.QuickActionTile
import com.fitcoach.ai.core.designsystem.component.SectionHeader
import com.fitcoach.ai.core.designsystem.component.StatCard
import com.fitcoach.ai.core.designsystem.theme.TrainingColors
import com.fitcoach.ai.feature.session.SessionCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

private data class QuickAction(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: androidx.compose.ui.graphics.Color,
)

private val quickActions = listOf(
    QuickAction(Routes.WORKOUT, "Séance", "Entraînement en cours", Icons.Filled.PlayArrow, TrainingColors.Strength),
    QuickAction(Routes.CALENDAR, "Calendrier", "Planning de la semaine", Icons.Filled.CalendarMonth, TrainingColors.Mobility),
    QuickAction(Routes.HISTORY, "Historique", "Séances réalisées", Icons.Filled.History, TrainingColors.Cardio),
    QuickAction(Routes.STATS, "Statistiques", "Progression et volume", Icons.AutoMirrored.Filled.ShowChart, TrainingColors.Strength),
    QuickAction(Routes.RECOVERY, "Récupération", "Sommeil, fatigue, énergie", Icons.Filled.Bedtime, TrainingColors.Recovery),
    QuickAction(Routes.NUTRITION, "Nutrition", "Hydratation et besoins", Icons.Filled.Restaurant, TrainingColors.Nutrition),
)

@Composable
fun HomeScreen(onNavigate: (String) -> Unit, viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val profile = state.profile
    FitCoachScreen(title = "FitCoach AI", screenTag = Routes.HOME) {
        // Reprise après une fermeture de l'application (ou une sortie de l'écran) pendant une séance.
        state.workoutInProgress?.let { title ->
            item {
                Card(
                    ContentMaxWidth.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Séance en cours : $title", style = MaterialTheme.typography.titleMedium)
                        BigPrimaryButton("Reprendre la séance", onClick = { onNavigate(Routes.WORKOUT) },
                            icon = Icons.Filled.PlayArrow, modifier = Modifier.testTag("home_resume_workout"))
                    }
                }
            }
        }
        item { HeroCard(profile = profile, onOpenProgram = { onNavigate(Routes.PROGRAM) }) }
        state.nextSession?.let { next ->
            item {
                SectionHeader(if (next.date == state.today) "Séance du jour" else "Prochaine séance", ContentMaxWidth.fillMaxWidth())
            }
            item {
                SessionCard(next, onClick = { onNavigate(Routes.sessionDetail(next.id)) },
                    modifier = ContentMaxWidth.testTag("home_next_session"), highlight = next.date == state.today)
            }
            if (next.date == state.today && state.workoutInProgress == null) {
                item { ReadinessPrompt(state.readiness, onOpen = { onNavigate(Routes.RECOVERY) }) }
            }
        }

        item { SectionHeader("Cette semaine", ContentMaxWidth.fillMaxWidth()) }
        item {
            Row(ContentMaxWidth.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Séances", "${state.weekSessions}", Icons.Filled.LocalFireDepartment, TrainingColors.Cardio, Modifier.weight(1f).testTag("home_week_sessions"))
                StatCard("Minutes", "${state.weekMinutes}", Icons.Filled.Timer, TrainingColors.Strength, Modifier.weight(1f).testTag("home_week_minutes"))
                StatCard("Semaines actives", "${state.activeWeeks}", Icons.AutoMirrored.Filled.TrendingUp, TrainingColors.Mobility, Modifier.weight(1f).testTag("home_streak"))
            }
        }

        item { SectionHeader("Accès rapide", ContentMaxWidth.fillMaxWidth()) }
        quickActions.chunked(2).forEach { row ->
            item {
                Row(ContentMaxWidth.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { action ->
                        QuickActionTile(
                            title = action.title,
                            subtitle = action.subtitle,
                            icon = action.icon,
                            accent = action.accent,
                            onClick = { onNavigate(action.route) },
                            modifier = Modifier.weight(1f).testTag("quick_${action.route}"),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroCard(profile: UserProfile?, onOpenProgram: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = ContentMaxWidth.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(colors.primaryContainer.copy(alpha = 0.55f), colors.surfaceContainerHigh),
                    ),
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val name = profile?.firstName?.takeIf { it.isNotBlank() }
            Text(
                if (name != null) "Bonjour $name" else "Bonjour",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag("home_greeting"),
            )
            if (profile != null) {
                Text(
                    "Objectif principal : ${profile.primaryGoal.label}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("home_primary_goal"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = onOpenProgram, label = { Text("${profile.sessionsPerWeek} séances / sem.") })
                    AssistChip(onClick = onOpenProgram, label = { Text(profile.sessionDuration.label) })
                    AssistChip(onClick = onOpenProgram, label = { Text(profile.location.label) })
                }
            }
            BigPrimaryButton(
                text = "Voir mon programme",
                onClick = onOpenProgram,
                icon = Icons.Filled.FitnessCenter,
                modifier = Modifier.testTag("home_open_program"),
            )
        }
    }
}

/** Avant la séance du jour : inviter à indiquer sa forme, ou rappeler la recommandation. */
@Composable
private fun ReadinessPrompt(readiness: com.fitcoach.ai.core.engine.Readiness?, onOpen: () -> Unit) {
    val alert = readiness != null && readiness != com.fitcoach.ai.core.engine.Readiness.GOOD
    Card(
        onClick = onOpen,
        modifier = ContentMaxWidth.fillMaxWidth().testTag("home_readiness"),
        colors = CardDefaults.cardColors(
            containerColor = if (alert) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                when {
                    readiness == null -> "Comment vous sentez-vous aujourd'hui ?"
                    else -> "Forme du jour : " + com.fitcoach.ai.feature.recovery.readinessLabel(readiness).lowercase()
                },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                when (readiness) {
                    null -> "Indiquez votre sommeil, votre fatigue et votre énergie : la séance pourra être adaptée."
                    com.fitcoach.ai.core.engine.Readiness.GOOD -> "Rien à signaler : bonne séance !"
                    com.fitcoach.ai.core.engine.Readiness.STOP -> "Pas d'effort aujourd'hui. Touchez pour voir les recommandations."
                    else -> "Touchez pour adapter la séance du jour à votre forme."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
