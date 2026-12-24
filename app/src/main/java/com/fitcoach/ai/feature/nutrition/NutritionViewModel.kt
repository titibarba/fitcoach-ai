package com.fitcoach.ai.feature.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitcoach.ai.core.data.repository.DailyWater
import com.fitcoach.ai.core.data.repository.NutritionRepository
import com.fitcoach.ai.core.data.repository.NutritionSettings
import com.fitcoach.ai.core.data.repository.ProfileRepository
import com.fitcoach.ai.core.data.repository.WeightEntry
import com.fitcoach.ai.core.engine.NutritionEstimator
import com.fitcoach.ai.core.engine.NutritionGuidance
import com.fitcoach.ai.core.engine.NutritionScreening
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NutritionUiState(
    val loaded: Boolean = false,
    val settings: NutritionSettings = NutritionSettings(),
    val guidance: NutritionGuidance? = null,
    val water: List<DailyWater> = emptyList(),
    val weights: List<WeightEntry> = emptyList(),
    val weightWarning: String? = null,
    val currentWeightKg: Double? = null,
)

@HiltViewModel
class NutritionViewModel @Inject constructor(
    private val repository: NutritionRepository,
    profileRepository: ProfileRepository,
) : ViewModel() {

    val state: StateFlow<NutritionUiState> = combine(
        repository.settings, profileRepository.profile, repository.water, repository.weights,
    ) { settings, profile, water, weights ->
        NutritionUiState(
            loaded = true,
            settings = settings,
            guidance = if (settings.enabled && profile != null) NutritionEstimator.estimate(profile, settings.screening) else null,
            water = water,
            weights = weights,
            weightWarning = NutritionEstimator.weightTrendWarning(
                weights.filter { it.date >= repository.today().minusDays(28) }.map { it.date.toEpochDay() to it.kg },
            ),
            currentWeightKg = profile?.weightKg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NutritionUiState())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun enable(screening: NutritionScreening) = viewModelScope.launch { repository.enable(screening) }

    fun disable() = viewModelScope.launch {
        repository.disable()
        _message.value = "Module nutrition désactivé. Vos réponses au questionnaire ont été effacées."
    }

    fun deleteLogs() = viewModelScope.launch {
        repository.deleteLogs()
        _message.value = "Hydratation et pesées supprimées."
    }

    fun addWater(ml: Int) = viewModelScope.launch { repository.addWater(ml) }

    /** Accepte la virgule décimale (« 72,5 »). */
    fun logWeight(text: String) = viewModelScope.launch {
        val kg = text.trim().replace(',', '.').toDoubleOrNull()
        _message.value = if (kg != null && repository.logWeight(kg)) {
            "Poids enregistré. Les estimations utilisent désormais ce poids."
        } else {
            "Poids invalide : indiquez une valeur entre 30 et 300 kg."
        }
    }
}
