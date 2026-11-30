package com.fitcoach.ai.feature.stats

import androidx.compose.runtime.Composable
import com.fitcoach.ai.core.designsystem.component.UpcomingFeatureCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

@Composable
fun StatsScreen(onBack: () -> Unit) {
    FitCoachScreen(title = "Statistiques", screenTag = Routes.STATS, onBack = onBack) {
        item {
            UpcomingFeatureCard(
                phase = 6,
                title = "Tableau de bord de progression",
                items = listOf(
                    "Force, évolution des charges et volume d'entraînement",
                    "Durée hebdomadaire, nombre de séances, régularité mensuelle",
                    "Progression cardiovasculaire",
                    "Périodes : 7 jours, 30 jours, 90 jours, 1 an",
                ),
                modifier = ContentMaxWidth,
            )
        }
    }
}
