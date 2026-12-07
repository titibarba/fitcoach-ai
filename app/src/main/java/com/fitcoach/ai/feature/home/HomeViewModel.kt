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

data class HomeUiState(
    val profile: UserProfile? = null,
    val nextSession: ScheduledSession? = null,
    val today: LocalDate = LocalDate.now(),
    val workoutInProgress: String? = null,
    val weekSessions: Int = 0,
    val weekMinutes: Int = 0,
    val activeWeeks: Int = 0,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    profileRepository: ProfileRepository,
    planRepository: PlanRepository,
    workoutRepository: com.fitcoach.ai.core.data.repository.WorkoutRepository,
    historyRepository: com.fitcoach.ai.core.data.repository.HistoryRepository,
    clock: Clock,
) : ViewModel() {
    val state: StateFlow<HomeUiState> = combine(
        profileRepository.profile, planRepository.activePlan, workoutRepository.activeWorkout, historyRepository.stats,
    ) { profile, plan, active, stats ->
        val today = LocalDate.now(clock)
        // « Cette semaine » = depuis lundi.
        val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val week = stats.sessionCount(com.fitcoach.ai.core.engine.StatsPeriod.WEEK, today).filter { !it.start.isBefore(monday) }
        val minutes = stats.activeMinutes(com.fitcoach.ai.core.engine.StatsPeriod.WEEK, today).filter { !it.start.isBefore(monday) }
        HomeUiState(profile, plan?.nextSession(today), today, active?.title,
            weekSessions = week.sumOf { it.value }.toInt(),
            weekMinutes = minutes.sumOf { it.value }.toInt(),
            activeWeeks = stats.activeWeekStreak(today))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
