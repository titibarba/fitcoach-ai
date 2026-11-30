package com.fitcoach.ai.feature.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.fitcoach.ai.core.designsystem.component.BigSecondaryButton
import com.fitcoach.ai.core.designsystem.component.UpcomingFeatureCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

@Composable
fun CoachScreen(onNavigate: (String) -> Unit) {
    FitCoachScreen(title = "Coach IA", screenTag = Routes.COACH) {
        item {
            Card(
                modifier = ContentMaxWidth.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Principes de l'assistant", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "• Accès à vos données uniquement avec votre consentement explicite.\n" +
                            "• Aucune clé d'API secrète dans l'application : passage par un serveur intermédiaire.\n" +
                            "• L'assistant n'affirme jamais analyser une donnée à laquelle il n'a pas accès.\n" +
                            "• Le programme de base fonctionne sans IA et hors ligne.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
        item {
            UpcomingFeatureCard(
                phase = 7,
                title = "Assistant conversationnel (texte et voix, en français)",
                items = listOf(
                    "« Je n'ai que 20 minutes aujourd'hui. »",
                    "« Je suis fatigué, adapte mon entraînement. »",
                    "« Remplace cet exercice par un exercice avec haltères. »",
                    "« Analyse ma progression des quatre dernières semaines. »",
                    "« Prépare mon programme de la semaine prochaine. »",
                ),
                modifier = ContentMaxWidth,
            )
        }
        item {
            BigSecondaryButton(
                text = "Paramètres de confidentialité",
                onClick = { onNavigate(Routes.SETTINGS) },
                icon = Icons.Filled.Settings,
                modifier = ContentMaxWidth.fillMaxWidth().testTag("coach_open_settings"),
            )
        }
    }
}
