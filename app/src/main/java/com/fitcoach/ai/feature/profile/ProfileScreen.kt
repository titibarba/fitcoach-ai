package com.fitcoach.ai.feature.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.fitcoach.ai.core.designsystem.component.IconBadge
import com.fitcoach.ai.core.designsystem.component.UpcomingFeatureCard
import com.fitcoach.ai.core.designsystem.theme.TrainingColors
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

private data class ProfileLink(val route: String, val label: String, val icon: ImageVector)

private val links = listOf(
    ProfileLink(Routes.HISTORY, "Historique", Icons.Filled.History),
    ProfileLink(Routes.STATS, "Statistiques", Icons.AutoMirrored.Filled.ShowChart),
    ProfileLink(Routes.RECOVERY, "Récupération", Icons.Filled.Bedtime),
    ProfileLink(Routes.NUTRITION, "Nutrition", Icons.Filled.Restaurant),
    ProfileLink(Routes.SETTINGS, "Paramètres", Icons.Filled.Settings),
)

@Composable
fun ProfileScreen(onNavigate: (String) -> Unit) {
    FitCoachScreen(title = "Profil", screenTag = Routes.PROFILE) {
        item {
            Card(
                modifier = ContentMaxWidth.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    IconBadge(Icons.Filled.Person, TrainingColors.Strength, Modifier.size(56.dp))
                    Column {
                        Text("Profil non configuré", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "L'assistant de configuration arrive en phase 2.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item {
            UpcomingFeatureCard(
                phase = 2,
                title = "Configuration initiale et profil modifiable",
                items = listOf(
                    "Âge, taille, poids, niveau et expérience sportive",
                    "Objectifs multiples, disponibilités et durée des séances",
                    "Équipement, lieu, activités pratiquées et préférences",
                    "Limitations physiques déclarées (facultatif et confidentiel)",
                ),
                modifier = ContentMaxWidth,
            )
        }
        item {
            Card(modifier = ContentMaxWidth.fillMaxWidth()) {
                links.forEachIndexed { index, link ->
                    ListItem(
                        headlineContent = { Text(link.label) },
                        leadingContent = { Icon(link.icon, contentDescription = null) },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                        modifier = Modifier
                            .testTag("profile_link_${link.route}")
                            .clickable { onNavigate(link.route) },
                    )
                    if (index < links.lastIndex) HorizontalDivider()
                }
            }
        }
    }
}
