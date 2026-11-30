package com.fitcoach.ai.feature.recovery

import androidx.compose.runtime.Composable
import com.fitcoach.ai.core.designsystem.component.UpcomingFeatureCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

@Composable
fun RecoveryScreen(onBack: () -> Unit) {
    FitCoachScreen(title = "Récupération", screenTag = Routes.RECOVERY, onBack = onBack) {
        item {
            UpcomingFeatureCard(
                phase = 8,
                title = "Suivi de la récupération",
                items = listOf(
                    "Qualité du sommeil, fatigue, courbatures, énergie, motivation",
                    "Fréquence cardiaque au repos via Health Connect (avec consentement)",
                    "Indicateurs complémentaires, jamais un diagnostic médical",
                    "Recommandation de réduire ou suspendre l'effort en cas de signal d'alerte",
                ),
                modifier = ContentMaxWidth,
            )
        }
    }
}
