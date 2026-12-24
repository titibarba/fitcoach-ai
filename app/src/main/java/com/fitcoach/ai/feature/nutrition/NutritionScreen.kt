package com.fitcoach.ai.feature.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.core.designsystem.component.BarChart
import com.fitcoach.ai.core.designsystem.component.ChartEntry
import com.fitcoach.ai.core.designsystem.component.LineChart
import com.fitcoach.ai.core.designsystem.component.SectionHeader
import com.fitcoach.ai.core.designsystem.theme.TrainingColors
import com.fitcoach.ai.core.engine.NutritionEstimator
import com.fitcoach.ai.core.engine.NutritionGuidance
import com.fitcoach.ai.core.engine.NutritionScreening
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("d MMM", Locale.CANADA_FRENCH)
private val weekdayFormat = DateTimeFormatter.ofPattern("EEE d", Locale.CANADA_FRENCH)

@Composable
fun NutritionScreen(onBack: () -> Unit, viewModel: NutritionViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Supprimer vos données de nutrition ?") },
            text = { Text("L'hydratation et les pesées enregistrées seront définitivement supprimées de cet appareil.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; viewModel.deleteLogs() }, modifier = Modifier.testTag("nutrition_confirm_delete")) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } },
        )
    }
    FitCoachScreen(title = "Nutrition", screenTag = Routes.NUTRITION, onBack = onBack) {
        if (!state.loaded) return@FitCoachScreen
        item { DisclaimerCard() }
        message?.let { item { Text(it, color = MaterialTheme.colorScheme.primary, modifier = ContentMaxWidth.fillMaxWidth().testTag("nutrition_message")) } }
        if (!state.settings.enabled) {
            item { ActivationCard(onEnable = viewModel::enable) }
            item { GeneralTipsCard() }
            return@FitCoachScreen
        }
        state.guidance?.let { g -> item { GuidanceCard(g) } }
        item { SectionHeader("Hydratation", ContentMaxWidth.fillMaxWidth()) }
        item { WaterCard(state, onAdd = viewModel::addWater) }
        item { SectionHeader("Poids", ContentMaxWidth.fillMaxWidth()) }
        item { WeightCard(state, onLog = viewModel::logWeight) }
        item { SectionHeader("Repères", ContentMaxWidth.fillMaxWidth()) }
        item { GeneralTipsCard() }
        item {
            Column(ContentMaxWidth.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = viewModel::disable, modifier = Modifier.fillMaxWidth().testTag("nutrition_disable")) {
                    Text("Désactiver le module (et modifier mes réponses)")
                }
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth().testTag("nutrition_delete")) {
                    Text("Supprimer mon hydratation et mes pesées", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun DisclaimerCard() {
    Card(
        modifier = ContentMaxWidth.fillMaxWidth().testTag("nutrition_disclaimer"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Text(
            "Module facultatif. Les estimations sont des repères généraux, pas un plan alimentaire ni un avis médical. " +
                "Elles ne remplacent pas une consultation avec une ou un nutritionniste, une ou un diététiste ou un médecin.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun ActivationCard(onEnable: (NutritionScreening) -> Unit) {
    var pregnant by rememberSaveable { mutableStateOf(false) }
    var disorder by rememberSaveable { mutableStateOf(false) }
    var medical by rememberSaveable { mutableStateOf(false) }
    Card(ContentMaxWidth.fillMaxWidth().testTag("nutrition_activation")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Avant de commencer", style = MaterialTheme.typography.titleMedium)
            Text(
                "Quelques questions de sécurité. Si l'une s'applique à vous, aucun chiffre ne sera proposé : " +
                    "seul un professionnel peut alors vous conseiller. Vos réponses restent chiffrées sur cet appareil.",
                style = MaterialTheme.typography.bodyMedium,
            )
            CheckRow("Je suis enceinte ou j'allaite", pregnant, "screen_pregnant") { pregnant = it }
            CheckRow("J'ai, ou j'ai eu, un trouble alimentaire", disorder, "screen_eating_disorder") { disorder = it }
            CheckRow("J'ai une condition médicale qui touche l'alimentation (diabète, maladie rénale, etc.)", medical, "screen_medical") { medical = it }
            Button(
                onClick = { onEnable(NutritionScreening(pregnant, disorder, medical)) },
                modifier = Modifier.fillMaxWidth().testTag("nutrition_enable"),
            ) { Text("Activer le module nutrition") }
        }
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
    }
}

private fun range(r: IntRange, unit: String) = "${r.first} à ${r.last} $unit"

@Composable
private fun GuidanceCard(g: NutritionGuidance) {
    var showDetails by rememberSaveable { mutableStateOf(false) }
    Card(ContentMaxWidth.fillMaxWidth().testTag("nutrition_guidance")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Vos repères quotidiens", style = MaterialTheme.typography.titleMedium)
            if (!g.numbersAvailable) {
                g.warnings.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("nutrition_professional")) }
                Text("Les repères généraux plus bas restent valables pour tous.", style = MaterialTheme.typography.bodySmall)
                return@Column
            }
            GuidanceRow("Énergie", range(g.energyKcal!!, "kcal"), "nutrition_energy")
            GuidanceRow("Protéines", range(g.proteinGrams!!, "g"), "nutrition_protein")
            GuidanceRow("Eau", "${"%.1f".format(g.waterMl!!.first / 1000.0)} à ${"%.1f".format(g.waterMl!!.last / 1000.0)} L".replace('.', ','), "nutrition_water")
            Text("+ environ ${g.waterPerTrainingHourMl} ml par heure d'entraînement", style = MaterialTheme.typography.bodySmall)
            g.warnings.forEach { Text("⚠ $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            TextButton(onClick = { showDetails = !showDetails }, modifier = Modifier.testTag("nutrition_details_toggle")) {
                Text(if (showDetails) "Masquer le calcul" else "Comment c'est calculé ?")
            }
            if (showDetails) {
                g.explanations.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                Text(
                    "Ces formules donnent une moyenne : votre besoin réel peut varier de ± 10 % ou plus. " +
                        "Ajustez selon l'évolution de votre poids et de votre énergie sur plusieurs semaines.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun GuidanceRow(label: String, value: String, tag: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Text(value, style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag(tag))
    }
}

@Composable
private fun WaterCard(state: NutritionUiState, onAdd: (Int) -> Unit) {
    val today = state.water.lastOrNull()?.ml ?: 0
    val target = state.guidance?.takeIf { it.numbersAvailable }?.waterMl?.first
    Card(ContentMaxWidth.fillMaxWidth().testTag("water_card")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.LocalDrink, contentDescription = null, tint = TrainingColors.Cardio)
                Text(
                    "Aujourd'hui : ${"%.2f".format(today / 1000.0).replace('.', ',')} L" + (target?.let { " / ${"%.1f".format(it / 1000.0).replace('.', ',')} L" } ?: ""),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("water_today"),
                )
            }
            if (target != null) LinearProgressIndicator(progress = { (today.toFloat() / target).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onAdd(250) }, modifier = Modifier.weight(1f).testTag("water_add_250")) { Text("+ 250 ml") }
                Button(onClick = { onAdd(500) }, modifier = Modifier.weight(1f).testTag("water_add_500")) { Text("+ 500 ml") }
                OutlinedButton(onClick = { onAdd(-250) }, enabled = today > 0, modifier = Modifier.weight(1f).testTag("water_remove_250")) { Text("− 250") }
            }
            if (state.water.any { it.ml > 0 }) {
                BarChart("14 derniers jours", state.water.map { ChartEntry(it.date.format(dayFormat), it.date.format(weekdayFormat), it.ml / 1000.0) },
                    TrainingColors.Cardio, { "${"%.2f".format(it).replace('.', ',')} L" }, "chart_water")
            }
        }
    }
}

@Composable
private fun WeightCard(state: NutritionUiState, onLog: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Card(ContentMaxWidth.fillMaxWidth().testTag("weight_card")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.currentWeightKg?.let { Text("Poids actuel du profil : ${NutritionEstimator.fmt1(it)} kg", style = MaterialTheme.typography.titleMedium) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Poids du jour (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("weight_input"),
                )
                Button(onClick = { onLog(text); text = "" }, enabled = text.isNotBlank(), modifier = Modifier.testTag("weight_save")) { Text("Enregistrer") }
            }
            Text(
                "Pesez-vous au plus une fois par semaine, le matin, dans les mêmes conditions : le poids varie naturellement d'un jour à l'autre.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.weightWarning?.let { Text("⚠ $it", color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("weight_warning")) }
            if (state.weights.size >= 2) {
                HorizontalDivider()
                LineChart("Évolution du poids", state.weights.map { ChartEntry(it.date.format(dayFormat), it.date.format(dayFormat), it.kg) },
                    TrainingColors.Nutrition, { "${NutritionEstimator.fmt1(it)} kg" }, "chart_weight")
            }
        }
    }
}

@Composable
private fun GeneralTipsCard() {
    Card(ContentMaxWidth.fillMaxWidth().testTag("nutrition_tips")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Repères généraux (Guide alimentaire canadien)", style = MaterialTheme.typography.titleMedium)
            listOf(
                "Remplissez la moitié de l'assiette de légumes et de fruits, un quart d'aliments protéinés, un quart d'aliments à grains entiers.",
                "Faites de l'eau votre boisson de choix.",
                "Privilégiez les aliments peu transformés ; limitez ceux riches en sodium, en sucres ou en gras saturés.",
                "Autour de l'entraînement : un repas ou une collation 1 à 3 h avant, et des protéines avec des glucides dans les heures qui suivent.",
                "Aucun supplément n'est nécessaire pour progresser ; demandez conseil avant d'en prendre.",
            ).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
