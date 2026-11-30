package com.fitcoach.ai.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShieldMoon
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.designsystem.component.IconBadge
import com.fitcoach.ai.core.designsystem.theme.TrainingColors
import com.fitcoach.ai.core.model.EquipmentFilter
import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.ExerciseCategory
import com.fitcoach.ai.core.model.ExerciseFilter
import com.fitcoach.ai.core.model.MuscleGroup
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import com.fitcoach.ai.ui.difficultyLabel
import com.fitcoach.ai.ui.doseLabel
import com.fitcoach.ai.ui.equipmentLabel
import com.fitcoach.ai.ui.label

fun ExerciseCategory.color(): Color = when (this) {
    ExerciseCategory.STRENGTH -> TrainingColors.Strength
    ExerciseCategory.CARDIO -> TrainingColors.Cardio
    ExerciseCategory.MOBILITY -> TrainingColors.Mobility
    ExerciseCategory.CORE -> TrainingColors.Recovery
}

fun ExerciseCategory.icon(): ImageVector = when (this) {
    ExerciseCategory.STRENGTH -> Icons.Filled.FitnessCenter
    ExerciseCategory.CARDIO -> Icons.AutoMirrored.Filled.DirectionsRun
    ExerciseCategory.MOBILITY -> Icons.Filled.SelfImprovement
    ExerciseCategory.CORE -> Icons.Filled.ShieldMoon
}

@Composable
fun LibraryScreen(onOpenExercise: (String) -> Unit, viewModel: LibraryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LibraryContent(state, viewModel::updateFilter, viewModel::resetFilters, onOpenExercise)
}

@Composable
fun LibraryContent(
    state: LibraryUiState,
    onFilterChange: ((ExerciseFilter) -> ExerciseFilter) -> Unit,
    onReset: () -> Unit,
    onOpenExercise: (String) -> Unit,
) {
    val f = state.filter
    FitCoachScreen(title = "Exercices", screenTag = Routes.LIBRARY) {
        item {
            OutlinedTextField(
                value = f.query,
                onValueChange = { q -> onFilterChange { it.copy(query = q) } },
                placeholder = { Text("Rechercher (ex. squat, épaules)") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (f.query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onFilterChange { it.copy(query = "") } }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Effacer la recherche")
                        }
                    }
                } else null,
                singleLine = true,
                modifier = ContentMaxWidth.fillMaxWidth().testTag("library_search"),
            )
        }
        item {
            FilterRow(
                options = listOf<ExerciseCategory?>(null) + ExerciseCategory.entries,
                selected = f.category,
                label = { it?.label ?: "Tous" },
                tag = { "filter_category_${it?.name ?: "ALL"}" },
                onSelect = { c -> onFilterChange { it.copy(category = c) } },
            )
        }
        item {
            FilterRow(
                options = listOf<MuscleGroup?>(null) + MuscleGroup.entries,
                selected = f.muscle,
                label = { it?.label ?: "Tous les muscles" },
                tag = { "filter_muscle_${it?.name ?: "ALL"}" },
                onSelect = { m -> onFilterChange { it.copy(muscle = m) } },
            )
        }
        item {
            FilterRow(
                options = EquipmentFilter.entries.toList(),
                selected = f.equipment,
                label = { it.label },
                tag = { "filter_equipment_${it.name}" },
                onSelect = { e -> onFilterChange { it.copy(equipment = e) } },
            )
        }
        item {
            FilterRow(
                options = listOf<Int?>(null, 1, 2, 3),
                selected = f.difficulty,
                label = { it?.let(::difficultyLabel) ?: "Tous niveaux" },
                tag = { "filter_difficulty_${it ?: "ALL"}" },
                onSelect = { d -> onFilterChange { it.copy(difficulty = d) } },
            )
        }
        item {
            Row(ContentMaxWidth.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (state.loading) "Chargement…" else "${state.results.size} exercice(s) sur ${state.total}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).testTag("library_count"),
                )
                if (f.isActive) {
                    TextButton(onClick = onReset, modifier = Modifier.testTag("library_reset")) {
                        Text("Réinitialiser")
                    }
                }
            }
        }
        if (state.loading) {
            item { CircularProgressIndicator() }
        } else if (state.results.isEmpty()) {
            item {
                Text(
                    "Aucun exercice ne correspond à ces filtres.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = ContentMaxWidth.fillMaxWidth().padding(vertical = 24.dp).testTag("library_empty"),
                )
            }
        } else {
            items(state.results, key = { it.id }) { exercise ->
                ExerciseRow(exercise, onClick = { onOpenExercise(exercise.id) })
            }
        }
    }
}

@Composable
private fun <T> FilterRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    tag: (T) -> String,
    onSelect: (T) -> Unit,
) {
    LazyRow(
        modifier = ContentMaxWidth.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 0.dp),
    ) {
        items(options) { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                modifier = Modifier.testTag(tag(option)),
            )
        }
    }
}

@Composable
private fun ExerciseRow(exercise: Exercise, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = ContentMaxWidth.fillMaxWidth().testTag("exercise_${exercise.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(exercise.category.icon(), exercise.category.color())
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(exercise.nameFr, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${exercise.primaryMuscle.label} · ${difficultyLabel(exercise.difficulty)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${exercise.equipmentLabel()} · ${exercise.doseLabel()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
