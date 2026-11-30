package com.fitcoach.ai.feature.workout

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import com.fitcoach.ai.core.designsystem.component.BigSecondaryButton
import com.fitcoach.ai.core.designsystem.component.UpcomingFeatureCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

@Composable
fun WorkoutScreen(
    keepScreenOn: Boolean,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    // Préférence « garder l'écran allumé pendant l'entraînement » (Paramètres).
    val view = LocalView.current
    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    FitCoachScreen(title = "Entraînement", screenTag = Routes.WORKOUT, onBack = onBack) {
        item {
            UpcomingFeatureCard(
                phase = 5,
                title = "Suivi de séance en direct",
                items = listOf(
                    "Exercice, instructions, séries, répétitions, charge et repos",
                    "Validation des séries, modification des répétitions et de la charge",
                    "Passer, remplacer un exercice, mettre en pause, terminer",
                    "Chronomètre et minuteur de récupération",
                    "Sauvegarde automatique en cas de fermeture de l'application",
                ),
                modifier = ContentMaxWidth,
            )
        }
        item {
            BigSecondaryButton(
                text = "Parcourir les exercices",
                onClick = { onNavigate(Routes.LIBRARY) },
                icon = Icons.AutoMirrored.Filled.MenuBook,
                modifier = ContentMaxWidth.fillMaxWidth().testTag("workout_open_library"),
            )
        }
    }
}
