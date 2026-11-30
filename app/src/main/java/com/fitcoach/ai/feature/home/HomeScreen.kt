package com.fitcoach.ai.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
fun HomeScreen(onNavigate: (String) -> Unit) {
    FitCoachScreen(title = "FitCoach AI", screenTag = Routes.HOME) {
        item { HeroCard(onConfigure = { onNavigate(Routes.PROFILE) }) }

        item { SectionHeader("Cette semaine", ContentMaxWidth.fillMaxWidth()) }
        item {
            // Aucune séance n'est encore enregistrée : les compteurs reflètent la réalité (0).
            Row(ContentMaxWidth.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Séances", "0", Icons.Filled.LocalFireDepartment, TrainingColors.Cardio, Modifier.weight(1f))
                StatCard("Minutes", "0", Icons.Filled.Timer, TrainingColors.Strength, Modifier.weight(1f))
                StatCard("Série", "0", Icons.AutoMirrored.Filled.TrendingUp, TrainingColors.Mobility, Modifier.weight(1f), unit = "j")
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

@Composable
private fun HeroCard(onConfigure: () -> Unit) {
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
            Text("Prêt à bouger ?", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Votre programme personnalisé sera généré à partir de votre profil : " +
                    "objectifs, disponibilités, matériel et niveau.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            BigPrimaryButton(
                text = "Configurer mon profil",
                onClick = onConfigure,
                icon = Icons.Filled.Tune,
                modifier = Modifier.testTag("home_configure_profile"),
            )
        }
    }
}
