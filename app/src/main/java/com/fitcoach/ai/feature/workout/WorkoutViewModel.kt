package com.fitcoach.ai.feature.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitcoach.ai.core.data.repository.ActiveWorkout
import com.fitcoach.ai.core.data.repository.ExerciseRepository
import com.fitcoach.ai.core.data.repository.PlanRepository
import com.fitcoach.ai.core.data.repository.ProfileRepository
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.core.data.repository.ScheduledSession
import com.fitcoach.ai.core.data.repository.SetInput
import com.fitcoach.ai.core.data.repository.WorkoutRepository
import com.fitcoach.ai.core.data.repository.WorkoutSummary
import com.fitcoach.ai.core.engine.ExerciseSelector
import com.fitcoach.ai.core.engine.ProgressionDecision
import com.fitcoach.ai.core.engine.ProgressionEngine
import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.Measurement
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Saisie en cours pour la série affichée. */
data class SetDraft(
    val reps: Int = 10,
    val weightKg: Double? = null,
    val durationSec: Int = 30,
    val rpe: Int? = null,
    val painPending: Boolean = false,
    val techniqueDoubt: Boolean = false,
)

data class WorkoutUiState(
    val loading: Boolean = true,
    val workout: ActiveWorkout? = null,
    val nowMs: Long = 0,
    val exercise: Exercise? = null,
    val recommendation: ProgressionDecision? = null,
    val alternatives: List<Exercise> = emptyList(),
    val draft: SetDraft = SetDraft(),
    val todaySession: ScheduledSession? = null,
    val summary: WorkoutSummary? = null,
) {
    val weightStep: Double get() = exercise?.let { ProgressionEngine.step(it) } ?: 1.0
    val loaded: Boolean get() = exercise != null && exercise.equipment.isNotEmpty() && exercise.measurement == Measurement.REPS
    val timed: Boolean get() = workout?.current?.durationSec != null
}

@HiltViewModel
class WorkoutViewModel @Inject constructor(
    private val workoutRepository: WorkoutRepository,
    private val planRepository: PlanRepository,
    exerciseRepository: ExerciseRepository,
    profileRepository: ProfileRepository,
    private val clock: Clock,
) : ViewModel() {

    private val draft = MutableStateFlow(SetDraft())
    private val recommendation = MutableStateFlow<ProgressionDecision?>(null)
    private val summary = MutableStateFlow<WorkoutSummary?>(null)

    /** Horloge d'affichage : chronomètre et repos sont recalculés à partir des horodatages enregistrés. */
    private val ticker = flow { while (true) { emit(clock.millis()); delay(1_000) } }

    private val context = combine(exerciseRepository.exercises, profileRepository.profile) { catalog, profile ->
        catalog to profile?.let { ExerciseSelector(catalog, it) }
    }

    private val today = planRepository.activePlan.map { plan ->
        plan?.sessions?.firstOrNull { it.date == LocalDate.now(clock) && it.status == ScheduleStatus.PLANNED }
            ?: plan?.nextSession(LocalDate.now(clock))
    }

    val state: StateFlow<WorkoutUiState> = combine(
        combine(workoutRepository.activeWorkout, ticker) { w, now -> w to now },
        context, draft, combine(recommendation, summary, today) { r, s, t -> Triple(r, s, t) },
    ) { (w, now), (catalog, selector), d, (rec, sum, todaySession) ->
        val current = w?.current
        val exercise = current?.let { c -> catalog.firstOrNull { it.id == c.exerciseId } }
        val alternatives = if (exercise != null && selector != null) {
            val variants = listOfNotNull(exercise.easierVariant?.exerciseId, exercise.harderVariant?.exerciseId)
            selector.allowed.filter { it.id != exercise.id && (it.id in variants || it.pattern == exercise.pattern) }
                .sortedBy { if (it.id == exercise.easierVariant?.exerciseId) 0 else if (it.id in variants) 1 else 2 }
                .take(8)
        } else emptyList()
        WorkoutUiState(false, w, now, exercise, rec, alternatives, d, todaySession, sum)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutUiState())

    init {
        // Préremplissage à chaque nouvel exercice : recommandation du moteur, sinon dernière saisie.
        viewModelScope.launch {
            workoutRepository.activeWorkout
                .map { w -> w?.let { Triple(it.sessionId, it.position?.exerciseIndex, it.current) } }
                .distinctUntilChanged { a, b -> a?.first == b?.first && a?.second == b?.second && a?.third?.exerciseId == b?.third?.exerciseId }
                .collect { key ->
                    val (sessionId, _, current) = key ?: return@collect
                    if (current == null) return@collect
                    val rec = workoutRepository.recommendation(current, sessionId)
                    recommendation.value = rec
                    draft.value = SetDraft(
                        reps = rec?.nextRepsTarget ?: current.repsMax ?: current.repsMin ?: 10,
                        weightKg = rec?.nextWeightKg,
                        durationSec = current.durationSec ?: 30,
                    )
                }
        }
    }

    fun start(scheduleId: Long) = viewModelScope.launch { summary.value = null; workoutRepository.start(scheduleId) }

    fun setReps(v: Int) = draft.update { it.copy(reps = v.coerceIn(0, 200)) }
    fun setWeight(v: Double?) = draft.update { it.copy(weightKg = v?.coerceIn(0.0, 500.0)) }
    fun setDuration(v: Int) = draft.update { it.copy(durationSec = v.coerceIn(5, 7_200)) }
    fun setRpe(v: Int?) = draft.update { it.copy(rpe = v) }
    fun toggleTechniqueDoubt() = draft.update { it.copy(techniqueDoubt = !it.techniqueDoubt) }

    fun validateSet() = viewModelScope.launch {
        val d = draft.value
        val timed = state.value.timed
        workoutRepository.logSet(
            SetInput(
                reps = if (timed) null else d.reps,
                weightKg = if (state.value.loaded) d.weightKg else null,
                durationSec = if (timed) d.durationSec else null,
                rpe = d.rpe,
                painReported = d.painPending,
                techniqueDoubt = d.techniqueDoubt,
            ),
        )
        // La charge et les répétitions restent pour la série suivante ; les signalements sont remis à zéro.
        draft.update { it.copy(painPending = false, techniqueDoubt = false, rpe = null) }
    }

    /** Douleur : on n'augmente jamais ; l'utilisateur choisit de passer, remplacer ou continuer prudemment. */
    fun painSkip() = viewModelScope.launch { workoutRepository.skipCurrentExercise(painReported = true) }
    fun painContinue() = draft.update { it.copy(painPending = true) }

    fun skipExercise() = viewModelScope.launch { workoutRepository.skipCurrentExercise() }
    fun replace(exercise: Exercise) = viewModelScope.launch { workoutRepository.replaceCurrentExercise(exercise.id, exercise.nameFr) }
    fun extendRest() = viewModelScope.launch { workoutRepository.extendRest(30) }
    fun skipRest() = viewModelScope.launch { workoutRepository.skipRest() }
    fun togglePause() = viewModelScope.launch {
        if (state.value.workout?.paused == true) workoutRepository.resume() else workoutRepository.pause()
    }

    fun finish(rpe: Int?, notes: String) = viewModelScope.launch {
        summary.value = workoutRepository.finish(rpe, notes)
    }

    fun abandon() = viewModelScope.launch { workoutRepository.abandon() }
    fun dismissSummary() { summary.value = null }
}
