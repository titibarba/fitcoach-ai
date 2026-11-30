package com.fitcoach.ai.feature.program

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.fitcoach.ai.core.designsystem.component.BigSecondaryButton
import com.fitcoach.ai.core.designsystem.component.UpcomingFeatureCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

@Composable
fun ProgramScreen(onNavigate: (String) -> Unit) {
    FitCoachScreen(title = "Mon programme", screenTag = Routes.PROGRAM) {
        item {
            UpcomingFeatureCard(
                phase = 4,
                title = "Moteur de programmation",
                items = listOf(
                    "Programme hebdomadaire généré selon vos objectifs et disponibilités",
                    "Musculation, cardio, mobilité et endurance combinés",
                    "Séances de 15, 20, 30, 45 ou 60 minutes",
                    "Progression graduelle des charges et du cardio, journées de repos préservées",
                ),
                modifier = ContentMaxWidth,
            )
        }
        item {
            BigSecondaryButton(
                text = "Voir le calendrier",
                onClick = { onNavigate(Routes.CALENDAR) },
                icon = Icons.Filled.CalendarMonth,
                modifier = ContentMaxWidth.fillMaxWidth().testTag("program_open_calendar"),
            )
        }
    }
}
