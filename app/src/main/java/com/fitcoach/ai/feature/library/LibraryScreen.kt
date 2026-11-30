package com.fitcoach.ai.feature.library

import androidx.compose.runtime.Composable
import com.fitcoach.ai.core.designsystem.component.UpcomingFeatureCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

@Composable
fun LibraryScreen() {
    FitCoachScreen(title = "Exercices", screenTag = Routes.LIBRARY) {
        item {
            UpcomingFeatureCard(
                phase = 3,
                title = "Bibliothèque d'exercices (150+)",
                items = listOf(
                    "Poids du corps, haltères, barres, kettlebells, bandes, machines",
                    "Cardio, mobilité, stabilité et gainage",
                    "Instructions détaillées, erreurs fréquentes, variantes simplifiées et avancées",
                    "Filtres par groupe musculaire, matériel et difficulté",
                ),
                modifier = ContentMaxWidth,
            )
        }
    }
}
