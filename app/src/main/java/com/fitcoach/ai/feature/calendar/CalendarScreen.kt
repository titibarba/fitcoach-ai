package com.fitcoach.ai.feature.calendar

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.fitcoach.ai.core.designsystem.component.BigSecondaryButton
import com.fitcoach.ai.core.designsystem.component.UpcomingFeatureCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

@Composable
fun CalendarScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    FitCoachScreen(title = "Calendrier", screenTag = Routes.CALENDAR, onBack = onBack) {
        item {
            UpcomingFeatureCard(
                phase = 4,
                title = "Planification hebdomadaire",
                items = listOf(
                    "Planification automatique respectant vos disponibilités",
                    "Déplacement et modification manuelle des séances",
                    "Journées de récupération et marge pour les imprévus",
                    "Rappels personnalisables",
                ),
                modifier = ContentMaxWidth,
            )
        }
        item {
            BigSecondaryButton(
                text = "Voir mon programme",
                onClick = { onNavigate(Routes.PROGRAM) },
                icon = Icons.Filled.FitnessCenter,
                modifier = ContentMaxWidth.fillMaxWidth().testTag("calendar_open_program"),
            )
        }
    }
}
