package com.fitcoach.ai.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import android.net.Uri
import com.fitcoach.ai.BuildConfig
import com.fitcoach.ai.core.data.export.DataExporter
import com.fitcoach.ai.core.data.repository.PreferencesRepository
import com.fitcoach.ai.core.data.repository.TrainingPreferences
import com.fitcoach.ai.reminder.ReminderScheduler
import com.fitcoach.ai.core.data.repository.UserDataEraser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import com.fitcoach.ai.core.datastore.SettingsRepository
import com.fitcoach.ai.core.model.AppSettings
import com.fitcoach.ai.core.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val userDataEraser: UserDataEraser,
    private val dataExporter: DataExporter,
    private val preferencesRepository: PreferencesRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val trainingPreferences: StateFlow<TrainingPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrainingPreferences())

    fun setReminders(enabled: Boolean, minuteOfDay: Int) {
        viewModelScope.launch {
            preferencesRepository.setReminders(enabled, minuteOfDay)
            ReminderScheduler.schedule(context, enabled, minuteOfDay)
        }
    }

    private val _exportMessage = MutableStateFlow<String?>(null)
    val exportMessage: StateFlow<String?> = _exportMessage.asStateFlow()

    val suggestedExportFileName: String get() = "fitcoach-export-${LocalDate.now()}.json"

    /** Écrit l'export JSON dans le fichier choisi par l'utilisateur (sélecteur de documents Android). */
    fun exportTo(uri: Uri) {
        viewModelScope.launch {
            _exportMessage.value = "Exportation en cours…"
            _exportMessage.value = runCatching {
                val json = dataExporter.exportJson(appVersion = BuildConfig.VERSION_NAME)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
            }.fold(
                onSuccess = { "Données exportées." },
                onFailure = { "L'exportation a échoué. Réessayez avec un autre emplacement." },
            )
        }
    }


    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.setDynamicColor(enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { repository.setKeepScreenOnDuringWorkout(enabled) }
    }

    /** Efface toutes les données ; l'application revient automatiquement à la configuration initiale. */
    fun eraseAllData() {
        viewModelScope.launch { userDataEraser.eraseAll() }
    }
}
