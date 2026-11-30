package com.fitcoach.ai.core.data.catalog

import android.content.Context
import com.fitcoach.ai.core.database.entity.ExerciseEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class CatalogFile(val version: Int, val exercises: List<CatalogExercise>)

@Serializable
internal data class CatalogVariant(val exerciseId: String? = null, val label: String? = null)

@Serializable
internal data class CatalogExercise(
    val id: String,
    val nameFr: String,
    val nameEn: String,
    val category: String,
    val pattern: String,
    val primaryMuscle: String,
    val secondaryMuscles: List<String>,
    val difficulty: Int,
    val equipment: List<String>,
    val description: String,
    val instructions: List<String>,
    val commonMistakes: List<String>,
    val easierVariant: CatalogVariant? = null,
    val harderVariant: CatalogVariant? = null,
    val measurement: String,
    val sets: Int,
    val repsMin: Int? = null,
    val repsMax: Int? = null,
    val durationMinSec: Int? = null,
    val durationMaxSec: Int? = null,
    val restSec: Int,
    val perSide: Boolean,
    val stressedAreas: List<String>,
)

/** Catalogue d'exercices embarqué (généré par tools/exercise_catalog/generate.py). */
data class Catalog(val version: Int, val exercises: List<ExerciseEntity>)

interface ExerciseCatalogSource {
    fun load(): Catalog
}

@Singleton
class AssetExerciseCatalogSource @Inject constructor(
    @ApplicationContext private val context: Context,
) : ExerciseCatalogSource {

    private val cached by lazy {
        val text = context.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        parseCatalog(text)
    }

    override fun load(): Catalog = cached

    companion object {
        const val ASSET = "exercise_catalog.json"
    }
}

internal val catalogJson = Json { ignoreUnknownKeys = true }
private val stringList = ListSerializer(String.serializer())

internal fun encodeList(list: List<String>): String = catalogJson.encodeToString(stringList, list)
internal fun decodeList(json: String): List<String> =
    runCatching { catalogJson.decodeFromString(stringList, json) }.getOrDefault(emptyList())

fun parseCatalog(text: String): Catalog {
    val file = catalogJson.decodeFromString(CatalogFile.serializer(), text)
    return Catalog(file.version, file.exercises.map { it.toEntity(file.version) })
}

private fun CatalogExercise.toEntity(version: Int) = ExerciseEntity(
    id = id,
    nameFr = nameFr,
    nameEn = nameEn,
    description = description,
    category = category,
    pattern = pattern,
    primaryMuscle = primaryMuscle,
    secondaryMuscles = secondaryMuscles.joinToString(","),
    difficulty = difficulty,
    equipment = equipment.joinToString(","),
    instructionsJson = encodeList(instructions),
    mistakesJson = encodeList(commonMistakes),
    easierVariantId = easierVariant?.exerciseId,
    easierVariantLabel = easierVariant?.label,
    harderVariantId = harderVariant?.exerciseId,
    harderVariantLabel = harderVariant?.label,
    measurement = measurement,
    sets = sets,
    repsMin = repsMin,
    repsMax = repsMax,
    durationMinSec = durationMinSec,
    durationMaxSec = durationMaxSec,
    restSec = restSec,
    perSide = perSide,
    stressedAreas = stressedAreas.joinToString(","),
    isCustom = false,
    catalogVersion = version,
)
