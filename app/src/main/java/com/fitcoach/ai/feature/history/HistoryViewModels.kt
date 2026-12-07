package com.fitcoach.ai.feature.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitcoach.ai.core.data.repository.ExerciseRepository
import com.fitcoach.ai.core.data.repository.HistoryEntry
import com.fitcoach.ai.core.data.repository.HistoryRepository
import com.fitcoach.ai.core.data.repository.PersonalRecordView
import com.fitcoach.ai.core.engine.StatsPeriod
import com.fitcoach.ai.core.engine.TrainingStats
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class HistoryUiState(val loading: Boolean = true, val entries: List<HistoryEntry> = emptyList())

@HiltViewModel
class HistoryViewModel @Inject constructor(repository: HistoryRepository) : ViewModel() {
    val state: StateFlow<HistoryUiState> = repository.history.map { HistoryUiState(false, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())
}

data class HistoryDetailUiState(
    val loading: Boolean = true,
    val entry: HistoryEntry? = null,
    val names: Map<String, String> = emptyMap(),
)

@HiltViewModel
class HistoryDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: HistoryRepository,
    exerciseRepository: ExerciseRepository,
) : ViewModel() {
    private val id = checkNotNull(savedStateHandle.get<String>(Routes.ARG_SESSION_ID)).toLong()
    val state: StateFlow<HistoryDetailUiState> = combine(repository.entry(id), exerciseRepository.exercises) { e, catalog ->
        HistoryDetailUiState(false, e, catalog.associate { it.id to it.nameFr })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryDetailUiState())
}

data class StatsUiState(
    val loading: Boolean = true,
    val period: StatsPeriod = StatsPeriod.MONTH,
    val stats: TrainingStats? = null,
    val today: LocalDate = LocalDate.now(),
    val exercises: List<Pair<String, String>> = emptyList(),
    val selectedExercise: String? = null,
    val records: List<PersonalRecordView> = emptyList(),
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    repository: HistoryRepository,
    exerciseRepository: ExerciseRepository,
    private val clock: Clock,
) : ViewModel() {
    private val period = MutableStateFlow(StatsPeriod.MONTH)
    private val chosenExercise = MutableStateFlow<String?>(null)

    val state: StateFlow<StatsUiState> = combine(
        repository.stats, period, chosenExercise, exerciseRepository.exercises, repository.records,
    ) { stats, p, chosen, catalog, records ->
        val today = LocalDate.now(clock)
        val names = catalog.associate { it.id to it.nameFr }
        val loaded = stats.loadedExercises(p, today).map { it to (names[it] ?: it) }
        StatsUiState(
            loading = false, period = p, stats = stats, today = today, exercises = loaded,
            selectedExercise = chosen?.takeIf { c -> loaded.any { it.first == c } } ?: loaded.firstOrNull()?.first,
            records = records,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun setPeriod(p: StatsPeriod) { period.value = p }
    fun selectExercise(id: String) { chosenExercise.value = id }
}
