package com.fitcoach.ai.core.data.repository

import com.fitcoach.ai.core.data.catalog.ExerciseCatalogSource
import com.fitcoach.ai.core.data.catalog.decodeList
import com.fitcoach.ai.core.database.dao.ExerciseDao
import com.fitcoach.ai.core.database.entity.ExerciseEntity
import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.ExerciseCategory
import com.fitcoach.ai.core.model.ExerciseVariant
import com.fitcoach.ai.core.model.Measurement
import com.fitcoach.ai.core.model.MovementPattern
import com.fitcoach.ai.core.model.MuscleGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

interface ExerciseRepository {
    /** Tous les exercices, triés par nom français. Installe ou met à jour le catalogue au besoin. */
    val exercises: Flow<List<Exercise>>
    fun exercise(id: String): Flow<Exercise?>
    suspend fun ensureCatalogUpToDate()
}

@Singleton
class OfflineExerciseRepository @Inject constructor(
    private val dao: ExerciseDao,
    private val catalogSource: ExerciseCatalogSource,
) : ExerciseRepository {

    private val mutex = Mutex()
    private val collator = Collator.getInstance(Locale.FRENCH).apply { strength = Collator.PRIMARY }

    override val exercises: Flow<List<Exercise>> = flow {
        ensureCatalogUpToDate()
        emitAll(
            dao.observeAll().map { rows ->
                rows.mapNotNull { it.toModelOrNull() }.sortedWith(compareBy(collator) { it.nameFr })
            },
        )
    }

    override fun exercise(id: String): Flow<Exercise?> = flow {
        ensureCatalogUpToDate()
        emitAll(dao.observeById(id).map { it?.toModelOrNull() })
    }

    /** Vérification peu coûteuse ; la mise à jour n'a lieu qu'à l'installation, après une mise à jour ou un effacement. */
    override suspend fun ensureCatalogUpToDate() = withContext(Dispatchers.IO) {
        // Le verrou est pris et rendu entièrement en arrière-plan : sa libération ne dépend jamais
        // du fil principal (évite tout interblocage si celui-ci est occupé).
        mutex.withLock {
            val catalog = catalogSource.load()
            if (dao.countCatalogAtVersion(catalog.version) != catalog.exercises.size) {
                dao.replaceCatalog(catalog.exercises)
            }
        }
    }
}

private inline fun <reified T : Enum<T>> String.enumSet(): Set<T> =
    split(',').filter { it.isNotBlank() }.mapNotNull { n -> enumValues<T>().firstOrNull { it.name == n } }.toSet()

private inline fun <reified T : Enum<T>> String.enumOrNull(): T? = enumValues<T>().firstOrNull { it.name == this }

/** Une ligne invalide (valeur inconnue) est ignorée plutôt que de faire planter l'application. */
internal fun ExerciseEntity.toModelOrNull(): Exercise? {
    return Exercise(
        id = id,
        nameFr = nameFr,
        nameEn = nameEn,
        description = description,
        category = category.enumOrNull<ExerciseCategory>() ?: return null,
        pattern = pattern.enumOrNull<MovementPattern>() ?: return null,
        primaryMuscle = primaryMuscle.enumOrNull<MuscleGroup>() ?: return null,
        secondaryMuscles = secondaryMuscles.enumSet(),
        difficulty = difficulty.coerceIn(1, 3),
        equipment = equipment.enumSet<Equipment>(),
        instructions = decodeList(instructionsJson),
        commonMistakes = decodeList(mistakesJson),
        easierVariant = variant(easierVariantId, easierVariantLabel),
        harderVariant = variant(harderVariantId, harderVariantLabel),
        measurement = measurement.enumOrNull<Measurement>() ?: Measurement.REPS,
        sets = sets,
        repsMin = repsMin,
        repsMax = repsMax,
        durationMinSec = durationMinSec,
        durationMaxSec = durationMaxSec,
        restSec = restSec,
        perSide = perSide,
        stressedAreas = stressedAreas.enumSet<BodyArea>(),
        isCustom = isCustom,
    )
}

private fun variant(id: String?, label: String?) =
    if (id == null && label == null) null else ExerciseVariant(id, label)
