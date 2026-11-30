package com.fitcoach.ai.feature.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcoach.ai.BuildConfig
import com.fitcoach.ai.core.designsystem.component.SectionHeader
import com.fitcoach.ai.core.model.AppSettings
import com.fitcoach.ai.core.model.ThemeMode
import com.fitcoach.ai.navigation.Routes
import com.fitcoach.ai.ui.ContentMaxWidth
import com.fitcoach.ai.ui.FitCoachScreen

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val exportMessage by viewModel.exportMessage.collectAsStateWithLifecycle()
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.exportTo(uri) }
    SettingsContent(
        settings = settings,
        dynamicColorSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        onBack = onBack,
        onThemeModeChange = viewModel::setThemeMode,
        onDynamicColorChange = viewModel::setDynamicColor,
        onKeepScreenOnChange = viewModel::setKeepScreenOn,
        onEraseAllData = viewModel::eraseAllData,
        exportMessage = exportMessage,
        onExport = { exportLauncher.launch(viewModel.suggestedExportFileName) },
    )
}

private val themeLabels = listOf(
    ThemeMode.SYSTEM to "Système",
    ThemeMode.LIGHT to "Clair",
    ThemeMode.DARK to "Sombre",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    settings: AppSettings,
    dynamicColorSupported: Boolean,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onEraseAllData: () -> Unit = {},
    exportMessage: String? = null,
    onExport: () -> Unit = {},
) {
    var confirmErase by remember { mutableStateOf(false) }
    if (confirmErase) {
        EraseDataDialog(
            onConfirm = { confirmErase = false; onEraseAllData() },
            onDismiss = { confirmErase = false },
        )
    }
    FitCoachScreen(title = "Paramètres", screenTag = Routes.SETTINGS, onBack = onBack) {
        item { SectionHeader("Apparence", ContentMaxWidth.fillMaxWidth()) }
        item {
            Card(ContentMaxWidth.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Thème", style = MaterialTheme.typography.titleMedium)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        themeLabels.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index, themeLabels.size),
                                modifier = Modifier.testTag("theme_${mode.name}"),
                            ) { Text(label) }
                        }
                    }
                }
                HorizontalDivider()
                ListItem(
                    colors = transparentListItem(),
                    headlineContent = { Text("Couleurs dynamiques") },
                    supportingContent = {
                        Text(
                            if (dynamicColorSupported) "Utiliser les couleurs de votre fond d'écran"
                            else "Nécessite Android 12 ou plus récent",
                        )
                    },
                    trailingContent = {
                        Switch(
                            checked = settings.dynamicColor && dynamicColorSupported,
                            onCheckedChange = onDynamicColorChange,
                            enabled = dynamicColorSupported,
                            modifier = Modifier.testTag("switch_dynamic_color"),
                        )
                    },
                )
            }
        }

        item { SectionHeader("Entraînement", ContentMaxWidth.fillMaxWidth()) }
        item {
            Card(ContentMaxWidth.fillMaxWidth()) {
                ListItem(
                    colors = transparentListItem(),
                    headlineContent = { Text("Garder l'écran allumé") },
                    supportingContent = { Text("Pendant une séance en cours") },
                    trailingContent = {
                        Switch(
                            checked = settings.keepScreenOnDuringWorkout,
                            onCheckedChange = onKeepScreenOnChange,
                            modifier = Modifier.testTag("switch_keep_screen_on"),
                        )
                    },
                )
            }
        }

        item { SectionHeader("Confidentialité", ContentMaxWidth.fillMaxWidth()) }
        item {
            Card(ContentMaxWidth.fillMaxWidth()) {
                Text(
                    "Vos données restent stockées sur cet appareil, sans compte ni sauvegarde automatique " +
                        "vers le cloud. Les limitations physiques sont chiffrées (Android Keystore).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
                HorizontalDivider()
                ListItem(
                    colors = transparentListItem(),
                    headlineContent = { Text("Exporter mes données") },
                    supportingContent = {
                        Text(exportMessage ?: "Fichier JSON lisible : profil, séances, récupération. Vous choisissez l'emplacement.")
                    },
                    leadingContent = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                    modifier = Modifier.testTag("export_data").clickable(onClick = onExport),
                )
                HorizontalDivider()
                ListItem(
                    colors = transparentListItem(),
                    headlineContent = { Text("Supprimer toutes mes données", color = MaterialTheme.colorScheme.error) },
                    supportingContent = { Text("Profil, préférences et clé de chiffrement. Action irréversible.") },
                    leadingContent = {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    modifier = Modifier.testTag("delete_all_data").clickable { confirmErase = true },
                )
            }
        }

        item { SectionHeader("À propos", ContentMaxWidth.fillMaxWidth()) }
        item {
            Card(ContentMaxWidth.fillMaxWidth()) {
                ListItem(
                    colors = transparentListItem(),
                    headlineContent = { Text("Version") },
                    supportingContent = { Text(BuildConfig.VERSION_NAME) },
                )
            }
        }
    }
}

@Composable
private fun transparentListItem() = ListItemDefaults.colors(containerColor = Color.Transparent)

@Composable
private fun EraseDataDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null) },
        title = { Text("Supprimer toutes vos données ?") },
        text = {
            Text(
                "Votre profil, vos préférences et la clé de chiffrement seront définitivement supprimés " +
                    "de cet appareil. L'application reviendra à la configuration initiale.",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_delete")) {
                Text("Supprimer", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("cancel_delete")) { Text("Annuler") }
        },
    )
}
