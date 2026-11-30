package com.fitcoach.ai.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitcoach.ai.core.data.repository.PlanRepository
import com.fitcoach.ai.core.data.repository.ProfileRepository
import com.fitcoach.ai.core.data.repository.ScheduledSession
import com.fitcoach.ai.core.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class HomeUiState(val profile: UserProfile? = null, val nextSession: ScheduledSession? = null, val today: LocalDate = LocalDate.now())

@HiltViewModel
class HomeViewModel @Inject constructor(
    profileRepository: ProfileRepository,
    planRepository: PlanRepository,
    clock: Clock,
) : ViewModel() {
    val state: StateFlow<HomeUiState> = combine(profileRepository.profile, planRepository.activePlan) { profile, plan ->
        val today = LocalDate.now(clock)
        HomeUiState(profile, plan?.nextSession(today), today)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
