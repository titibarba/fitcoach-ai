package com.fitcoach.ai.feature.nutrition

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitcoach.ai.core.designsystem.component.UpcomingFeatureCard
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

@Composable
fun NutritionScreen(onBack: () -> Unit) {
    FitCoachScreen(title = "Nutrition", screenTag = Routes.NUTRITION, onBack = onBack) {
        item {
            Card(
                modifier = ContentMaxWidth.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            ) {
                Text(
                    "Module facultatif. Les estimations sont indicatives et ne remplacent pas " +
                        "une consultation avec un professionnel qualifié (nutritionniste, diététiste, médecin).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        item {
            UpcomingFeatureCard(
                phase = 9,
                title = "Nutrition et hydratation",
                items = listOf(
                    "Estimation des besoins énergétiques et objectif protéique",
                    "Suivi de l'hydratation et des habitudes alimentaires",
                    "Suivi des macronutriments et suggestions de repas",
                ),
                modifier = ContentMaxWidth,
            )
        }
    }
}
