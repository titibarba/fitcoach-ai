package com.fitcoach.ai.feature.history

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.testTag
import com.fitcoach.ai.core.designsystem.component.BigSecondaryButton
import com.fitcoach.ai.core.designsystem.component.UpcomingFeatureCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

@Composable
fun HistoryScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    FitCoachScreen(title = "Historique", screenTag = Routes.HISTORY, onBack = onBack) {
        item {
            UpcomingFeatureCard(
                phase = 6,
                title = "Journal des entraînements",
                items = listOf(
                    "Date, durée, exercices, séries, répétitions et charges",
                    "Distance, temps et intensité perçue pour le cardio",
                    "Commentaires de séance",
                ),
                modifier = ContentMaxWidth,
            )
        }
        item {
            BigSecondaryButton(
                text = "Voir les statistiques",
                onClick = { onNavigate(Routes.STATS) },
                icon = Icons.AutoMirrored.Filled.ShowChart,
                modifier = ContentMaxWidth.fillMaxWidth().testTag("history_open_stats"),
            )
        }
    }
}
