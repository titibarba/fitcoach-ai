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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.designsystem.component.IconBadge
import com.fitcoach.ai.core.designsystem.component.SectionHeader
import com.fitcoach.ai.core.designsystem.theme.TrainingColors
import com.fitcoach.ai.core.model.ProfileDraft
import com.fitcoach.ai.core.model.ProfileSection
import com.fitcoach.ai.core.model.UserProfile
import com.fitcoach.ai.feature.profile.form.summaryLines
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import com.fitcoach.ai.ui.label

private data class ProfileLink(val route: String, val label: String, val icon: ImageVector)

private val links = listOf(
    ProfileLink(Routes.HISTORY, "Historique", Icons.Filled.History),
    ProfileLink(Routes.STATS, "Statistiques", Icons.AutoMirrored.Filled.ShowChart),
    ProfileLink(Routes.RECOVERY, "Récupération", Icons.Filled.Bedtime),
    ProfileLink(Routes.NUTRITION, "Nutrition", Icons.Filled.Restaurant),
    ProfileLink(Routes.SETTINGS, "Paramètres", Icons.Filled.Settings),
)

@Composable
fun ProfileScreen(onNavigate: (String) -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    FitCoachScreen(title = "Profil", screenTag = Routes.PROFILE) {
        val p = profile
        if (p == null) {
            item { CircularProgressIndicator() }
        } else {
            item { ProfileHeader(p) }
            val draft = ProfileDraft.from(p)
            item { SectionHeader("Mes informations", ContentMaxWidth.fillMaxWidth()) }
            ProfileSection.entries.forEach { section ->
                item {
                    SectionCard(
                        section = section,
                        lines = summaryLines(section, draft),
                        onEdit = { onNavigate(Routes.profileEdit(section)) },
                    )
                }
            }
        }
        item { SectionHeader("Suivi et réglages", ContentMaxWidth.fillMaxWidth()) }
        item {
            Card(modifier = ContentMaxWidth.fillMaxWidth()) {
                links.forEachIndexed { index, link ->
                    ListItem(
                        headlineContent = { Text(link.label) },
                        leadingContent = { Icon(link.icon, contentDescription = null) },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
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

@Composable
private fun ProfileHeader(p: UserProfile) {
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
                Text(
                    p.firstName.ifBlank { "Mon profil" },
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.testTag("profile_name"),
                )
                Text(
                    "${p.fitnessLevel.label} · objectif : ${p.primaryGoal.label.lowercase()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionCard(section: ProfileSection, lines: List<String>, onEdit: () -> Unit) {
    Card(
        modifier = ContentMaxWidth.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
            Column(Modifier.weight(1f)) {
                Text(section.label, style = MaterialTheme.typography.titleMedium)
                lines.forEach {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_${section.name}")) {
                Icon(Icons.Filled.Edit, contentDescription = "Modifier : ${section.label}")
            }
        }
    }
}
