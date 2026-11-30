package com.fitcoach.ai.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitcoach.ai.core.data.repository.ExerciseRepository
import com.fitcoach.ai.core.data.repository.ProfileRepository
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.ExerciseFilter
import com.fitcoach.ai.core.model.PhysicalLimitations
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class LibraryUiState(
    val loading: Boolean = true,
    val filter: ExerciseFilter = ExerciseFilter(),
    val results: List<Exercise> = emptyList(),
    val total: Int = 0,
    val userEquipment: Set<Equipment> = emptySet(),
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    exerciseRepository: ExerciseRepository,
    profileRepository: ProfileRepository,
) : ViewModel() {

    private val filter = MutableStateFlow(ExerciseFilter())

    val state: StateFlow<LibraryUiState> = combine(
        exerciseRepository.exercises,
        profileRepository.profile.map { it?.equipment.orEmpty() },
        filter,
    ) { all, equipment, f ->
        LibraryUiState(
            loading = false,
            filter = f,
            results = f.apply(all, equipment),
            total = all.size,
            userEquipment = equipment,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun updateFilter(transform: (ExerciseFilter) -> ExerciseFilter) = filter.update(transform)

    fun resetFilters() = filter.update { ExerciseFilter() }
}

data class ExerciseDetailUiState(
    val loading: Boolean = true,
    val exercise: Exercise? = null,
    /** Noms des variantes du catalogue, pour afficher des liens lisibles. */
    val variantNames: Map<String, String> = emptyMap(),
    val limitations: PhysicalLimitations = PhysicalLimitations(),
    val userEquipment: Set<Equipment>? = null,
)

@HiltViewModel
class ExerciseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    exerciseRepository: ExerciseRepository,
    profileRepository: ProfileRepository,
) : ViewModel() {
    private val id: String = checkNotNull(savedStateHandle[Routes.ARG_EXERCISE_ID])

    /** Charge uniquement l'exercice affiché et le nom de ses variantes (pas tout le catalogue). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<ExerciseDetailUiState> = exerciseRepository.exercise(id)
        .flatMapLatest { exercise ->
            val variantIds = listOfNotNull(exercise?.easierVariant?.exerciseId, exercise?.harderVariant?.exerciseId)
            val variants = if (variantIds.isEmpty()) flowOf(emptyList())
            else combine(variantIds.map { exerciseRepository.exercise(it) }) { it.toList() }
            combine(variants, profileRepository.profile) { variantList, profile ->
                ExerciseDetailUiState(
                    loading = false,
                    exercise = exercise,
                    variantNames = variantList.filterNotNull().associate { it.id to it.nameFr },
                    limitations = profile?.limitations ?: PhysicalLimitations(),
                    userEquipment = profile?.equipment,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExerciseDetailUiState())
}
