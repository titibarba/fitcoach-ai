package com.fitcoach.ai.feature.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitcoach.ai.core.data.repository.ProfileRepository
import com.fitcoach.ai.core.model.ProfileDraft
import com.fitcoach.ai.core.model.ProfileError
import com.fitcoach.ai.core.model.ProfileSection
import com.fitcoach.ai.core.model.UserProfile
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(repository: ProfileRepository) : ViewModel() {
    val profile: StateFlow<UserProfile?> = repository.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

data class ProfileEditUiState(
    val section: ProfileSection,
    val draft: ProfileDraft? = null,
    val showErrors: Boolean = false,
    val saved: Boolean = false,
) {
    val errors: Set<ProfileError> get() = if (showErrors) draft?.validate(section).orEmpty() else emptySet()
}

@HiltViewModel
class ProfileEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ProfileRepository,
) : ViewModel() {

    private val section = ProfileSection.valueOf(checkNotNull(savedStateHandle[Routes.ARG_SECTION]))
    private val _state = MutableStateFlow(ProfileEditUiState(section))
    val state: StateFlow<ProfileEditUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val profile = repository.profile.first()
            _state.update { it.copy(draft = profile?.let(ProfileDraft::from)) }
        }
    }

    fun updateDraft(draft: ProfileDraft) = _state.update { it.copy(draft = draft) }

    fun save(nowEpochMs: Long = System.currentTimeMillis()) {
        val draft = _state.value.draft ?: return
        if (draft.validate(section).isNotEmpty()) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        viewModelScope.launch {
            repository.saveProfile(draft.toProfile(nowEpochMs))
            _state.update { it.copy(saved = true) }
        }
    }
}
