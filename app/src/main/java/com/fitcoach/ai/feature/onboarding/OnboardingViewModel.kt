package com.fitcoach.ai.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitcoach.ai.core.data.repository.PlanRepository
import com.fitcoach.ai.core.data.repository.ProfileRepository
import com.fitcoach.ai.core.model.ProfileDraft
import com.fitcoach.ai.core.model.ProfileError
import com.fitcoach.ai.core.model.ProfileSection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class OnboardingStep(val section: ProfileSection?) {
    WELCOME(null),
    BODY(ProfileSection.BODY),
    EXPERIENCE(ProfileSection.EXPERIENCE),
    GOALS(ProfileSection.GOALS),
    AVAILABILITY(ProfileSection.AVAILABILITY),
    EQUIPMENT(ProfileSection.EQUIPMENT),
    PREFERENCES(ProfileSection.PREFERENCES),
    SUMMARY(null),
}

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val draft: ProfileDraft = ProfileDraft(),
    val showErrors: Boolean = false,
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
) {
    val errors: Set<ProfileError>
        get() = if (showErrors) step.section?.let(draft::validate).orEmpty() else emptySet()
    val stepNumber: Int get() = step.ordinal + 1
    val stepCount: Int get() = OnboardingStep.entries.size
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val planRepository: PlanRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    fun updateDraft(draft: ProfileDraft) = _state.update { it.copy(draft = draft) }

    fun next() = _state.update { s ->
        val sectionErrors = s.step.section?.let(s.draft::validate).orEmpty()
        when {
            sectionErrors.isNotEmpty() -> s.copy(showErrors = true)
            s.step == OnboardingStep.SUMMARY -> s
            else -> s.copy(step = OnboardingStep.entries[s.step.ordinal + 1], showErrors = false)
        }
    }

    fun back() = _state.update { s ->
        if (s.step.ordinal == 0) s
        else s.copy(step = OnboardingStep.entries[s.step.ordinal - 1], showErrors = false)
    }

    fun goTo(step: OnboardingStep) = _state.update { it.copy(step = step, showErrors = false) }

    /** Enregistre le profil ; la navigation vers l'accueil suit automatiquement l'apparition du profil. */
    fun finish(nowEpochMs: Long = System.currentTimeMillis()) {
        val s = _state.value
        val firstInvalid = OnboardingStep.entries.firstOrNull { step ->
            step.section?.let { s.draft.validate(it).isNotEmpty() } == true
        }
        if (firstInvalid != null) {
            _state.update { it.copy(step = firstInvalid, showErrors = true) }
            return
        }
        _state.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            runCatching {
                val profile = s.draft.toProfile(nowEpochMs)
                // Le programme est généré AVANT l'enregistrement du profil : l'enregistrement déclenche
                // la navigation vers l'accueil, qui ferme cet écran et annulerait une génération en cours.
                planRepository.generatePlanFor(profile)
                profileRepository.saveProfile(profile)
            }
                .onFailure { _state.update { it.copy(saving = false, saveFailed = true) } }
        }
    }
}
