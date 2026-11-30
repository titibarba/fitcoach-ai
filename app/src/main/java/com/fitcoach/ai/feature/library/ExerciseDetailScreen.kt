package com.fitcoach.ai.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.designsystem.component.SectionHeader
import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.ExerciseVariant
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import com.fitcoach.ai.ui.difficultyLabel
import com.fitcoach.ai.ui.doseLabel
import com.fitcoach.ai.ui.equipmentLabel
import com.fitcoach.ai.ui.formatSeconds
import com.fitcoach.ai.ui.label

@Composable
fun ExerciseDetailScreen(
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
    viewModel: ExerciseDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val exercise = state.exercise
    FitCoachScreen(title = exercise?.nameFr ?: "Exercice", screenTag = "exercise_detail", onBack = onBack) {
        when {
            state.loading -> item { CircularProgressIndicator() }
            exercise == null -> item { Text("Exercice introuvable.", modifier = Modifier.testTag("exercise_not_found")) }
            else -> detail(exercise, state, onOpenExercise)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun androidx.compose.foundation.lazy.LazyListScope.detail(
    e: Exercise,
    state: ExerciseDetailUiState,
    onOpenExercise: (String) -> Unit,
) {
    item {
        Card(ContentMaxWidth.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MuscleMap(e.primaryMuscle, e.secondaryMuscles, Modifier.widthIn(max = 280.dp).align(Alignment.CenterHorizontally))
                Text(e.nameEn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = {}, label = { Text(e.category.label) })
                    AssistChip(onClick = {}, label = { Text(difficultyLabel(e.difficulty)) })
                    AssistChip(onClick = {}, label = { Text(e.equipmentLabel()) })
                }
                Text(
                    "Muscle principal : ${e.primaryMuscle.label}",
                    style = MaterialTheme.typography.titleSmall,
                )
                if (e.secondaryMuscles.isNotEmpty()) {
                    Text(
                        "Secondaires : " + e.secondaryMuscles.sorted().joinToString(", ") { it.label },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    val conflicts = e.conflictsWith(state.limitations)
    if (conflicts.isNotEmpty()) {
        item {
            Card(
                ContentMaxWidth.fillMaxWidth().testTag("limitation_warning"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
                Row(Modifier.padding(14.dp)) {
                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Text(
                        "Cet exercice sollicite : ${conflicts.sorted().joinToString(", ") { it.label.lowercase() }}, " +
                            "une zone que vous avez signalée. Privilégiez la variante simplifiée, réduisez l'amplitude " +
                            "ou demandez l'avis d'un professionnel de la santé. Arrêtez en cas de douleur.",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
        }
    }
    val missing = state.userEquipment?.let { e.equipment - it }.orEmpty()
    if (missing.isNotEmpty()) {
        item {
            Text(
                "Matériel manquant d'après votre profil : " + missing.sorted().joinToString(", ") { it.label.lowercase() },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = ContentMaxWidth.fillMaxWidth().testTag("missing_equipment"),
            )
        }
    }
    item {
        Card(ContentMaxWidth.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Column(Modifier.padding(start = 10.dp)) {
                    Text("Recommandation de départ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        e.doseLabel() + if (e.restSec > 0) " · repos ${formatSeconds(e.restSec)}" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.testTag("exercise_dose"),
                    )
                    Text(
                        "Votre programme ajustera ces valeurs selon vos performances.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
    item { Text(e.description, style = MaterialTheme.typography.bodyLarge, modifier = ContentMaxWidth.fillMaxWidth()) }
    item { SectionHeader("Exécution", ContentMaxWidth.fillMaxWidth()) }
    e.instructions.forEachIndexed { i, step ->
        item {
            Row(ContentMaxWidth.fillMaxWidth().testTag("instruction_$i")) {
                Text("${i + 1}.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.widthIn(min = 28.dp))
                Text(step, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    item { SectionHeader("Erreurs fréquentes", ContentMaxWidth.fillMaxWidth()) }
    e.commonMistakes.forEach { mistake ->
        item {
            Row(ContentMaxWidth.fillMaxWidth()) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.padding(end = 8.dp))
                Text(mistake, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    item { SectionHeader("Variantes", ContentMaxWidth.fillMaxWidth()) }
    item {
        Card(ContentMaxWidth.fillMaxWidth()) {
            VariantRow("Plus facile", e.easierVariant, state.variantNames, "variant_easier", onOpenExercise)
            VariantRow("Plus difficile", e.harderVariant, state.variantNames, "variant_harder", onOpenExercise)
        }
    }
    if (e.stressedAreas.isNotEmpty()) {
        item {
            Text(
                "Articulations sollicitées : " + e.stressedAreas.sorted().joinToString(", ") { it.label.lowercase() },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = ContentMaxWidth.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun VariantRow(
    title: String,
    variant: ExerciseVariant?,
    names: Map<String, String>,
    tag: String,
    onOpenExercise: (String) -> Unit,
) {
    if (variant == null) return
    val id = variant.exerciseId
    val name = id?.let { names[it] } ?: variant.label ?: return
    val modifier = Modifier.testTag(tag)
    ListItem(
        overlineContent = { Text(title) },
        headlineContent = { Text(name) },
        trailingContent = if (id != null) {
            { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Voir l'exercice") }
        } else null,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = if (id != null) modifier.clickable { onOpenExercise(id) } else modifier,
    )
}
