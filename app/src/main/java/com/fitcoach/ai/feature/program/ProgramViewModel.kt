package com.fitcoach.ai.feature.program

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitcoach.ai.core.data.repository.ActivePlan
import com.fitcoach.ai.core.data.repository.MoveResult
import com.fitcoach.ai.core.data.repository.PlanRepository
import com.fitcoach.ai.core.data.repository.ProfileRepository
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.core.data.repository.ScheduledSession
import com.fitcoach.ai.core.data.repository.withProfileChange
import com.fitcoach.ai.core.engine.Readiness
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

data class ProgramUiState(
    val loading: Boolean = true,
    val hasProfile: Boolean = false,
    val plan: ActivePlan? = null,
    val profileChanged: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val generating: Boolean = false,
) {
    val currentWeek: Int? get() = plan?.weekOf(today)
    val finished: Boolean get() = plan != null && today.isAfter(plan.endDate)
    val thisWeek: List<ScheduledSession>
        get() {
            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            return plan?.sessions.orEmpty().filter { !it.date.isBefore(monday) && it.date.isBefore(monday.plusDays(7)) }
        }
}

@HiltViewModel
class ProgramViewModel @Inject constructor(
    private val planRepository: PlanRepository,
    profileRepository: ProfileRepository,
    private val clock: Clock,
) : ViewModel() {

    private val generating = MutableStateFlow(false)

    val state: StateFlow<ProgramUiState> = combine(
        planRepository.activePlan.withProfileChange(profileRepository.profile),
        profileRepository.profile.map { it != null },
        generating,
    ) { (plan, changed), hasProfile, gen ->
        ProgramUiState(false, hasProfile, plan, changed, LocalDate.now(clock), gen)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgramUiState())

    fun generate() {
        if (generating.value) return
        generating.value = true
        viewModelScope.launch {
            try { planRepository.generatePlan() } finally { generating.value = false }
        }
    }
}

data class CalendarDay(
    val date: LocalDate,
    val sessions: List<ScheduledSession>,
    val available: Boolean,
    val isToday: Boolean,
)

data class CalendarUiState(
    val loading: Boolean = true,
    val weekStart: LocalDate = LocalDate.now(),
    val days: List<CalendarDay> = emptyList(),
    val hasPlan: Boolean = false,
    val planWeek: Int? = null,
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    planRepository: PlanRepository,
    profileRepository: ProfileRepository,
    private val clock: Clock,
) : ViewModel() {

    private val weekOffset = MutableStateFlow(0L)

    val state: StateFlow<CalendarUiState> = combine(
        planRepository.activePlan, profileRepository.profile, weekOffset,
    ) { plan, profile, offset ->
        val today = LocalDate.now(clock)
        val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(offset)
        CalendarUiState(
            loading = false,
            weekStart = start,
            days = (0L until 7L).map { i ->
                val d = start.plusDays(i)
                CalendarDay(
                    date = d,
                    sessions = plan?.sessions.orEmpty().filter { it.date == d },
                    available = profile?.availableDays?.contains(d.dayOfWeek) == true,
                    isToday = d == today,
                )
            },
            hasPlan = plan != null,
            planWeek = plan?.weekOf(start.plusDays(3)),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())

    fun previousWeek() = weekOffset.update { it - 1 }
    fun nextWeek() = weekOffset.update { it + 1 }
    fun thisWeek() = weekOffset.update { 0 }
}

data class SessionDetailUiState(
    val loading: Boolean = true,
    val session: ScheduledSession? = null,
    /** Jours proposés pour un déplacement : (date, possible). */
    val moveOptions: List<Pair<LocalDate, Boolean>> = emptyList(),
    val message: String? = null,
    val stopAdvice: Boolean = false,
    /** Une autre séance est déjà en cours (reprise plutôt que démarrage). */
    val otherWorkoutInProgress: Boolean = false,
    val thisWorkoutInProgress: Boolean = false,
)

@HiltViewModel
class SessionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val planRepository: PlanRepository,
    private val workoutRepository: com.fitcoach.ai.core.data.repository.WorkoutRepository,
    private val clock: Clock,
) : ViewModel() {
    private val id: Long = checkNotNull(savedStateHandle.get<String>(Routes.ARG_SCHEDULE_ID)).toLong()
    private val feedback = MutableStateFlow<Pair<String?, Boolean>>(null to false)

    val state: StateFlow<SessionDetailUiState> = combine(
        planRepository.session(id), planRepository.activePlan, feedback, workoutRepository.activeWorkout,
    ) { session, plan, (msg, stop), active ->
        val today = LocalDate.now(clock)
        val taken = plan?.sessions.orEmpty().filter { it.id != id && it.status != ScheduleStatus.SKIPPED }.map { it.date }.toSet()
        SessionDetailUiState(
            loading = false,
            session = session,
            moveOptions = (0L until 14L).map { today.plusDays(it) }.map { it to (it !in taken) },
            message = msg,
            stopAdvice = stop,
            otherWorkoutInProgress = active != null && active.scheduleId != id,
            thisWorkoutInProgress = active?.scheduleId == id,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionDetailUiState())

    /** Démarre la séance (ou reprend celle en cours), puis [onStarted] ouvre l'écran d'entraînement. */
    fun start(onStarted: () -> Unit) = viewModelScope.launch {
        workoutRepository.start(id)
        onStarted()
    }

    fun move(date: LocalDate) = viewModelScope.launch {
        val msg = when (planRepository.moveSession(id, date)) {
            MoveResult.MOVED -> "Séance déplacée."
            MoveResult.DAY_TAKEN -> "Une séance est déjà prévue ce jour-là."
            MoveResult.IN_THE_PAST -> "Impossible de déplacer une séance dans le passé."
            MoveResult.NOT_MOVABLE -> "Une séance réalisée ne peut pas être déplacée."
            MoveResult.NOT_FOUND -> "Séance introuvable."
        }
        feedback.value = msg to false
    }

    fun adaptDuration(minutes: Int) = viewModelScope.launch {
        planRepository.adaptDuration(id, minutes)
        feedback.value = "Séance adaptée à $minutes minutes." to false
    }

    fun reportReadiness(readiness: Readiness) = viewModelScope.launch {
        val ok = planRepository.adaptForReadiness(id, readiness)
        feedback.value = when {
            !ok -> "Pas d'entraînement aujourd'hui. Consultez un professionnel de la santé. En cas de douleur " +
                "thoracique, de malaise ou de difficulté à respirer, appelez le 911." to true
            readiness == Readiness.POOR -> "Séance remplacée par une récupération active. Si la fatigue persiste plusieurs jours, " +
                "réduisez l'entraînement et parlez-en à un professionnel de la santé." to false
            else -> "Séance allégée selon votre forme du jour." to false
        }
    }

    fun skip() = viewModelScope.launch {
        planRepository.setStatus(id, ScheduleStatus.SKIPPED)
        feedback.value = "Séance marquée comme sautée." to false
    }

    fun restore() = viewModelScope.launch {
        planRepository.setStatus(id, ScheduleStatus.PLANNED)
        feedback.value = "Séance rétablie." to false
    }
}
