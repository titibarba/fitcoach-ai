package com.fitcoach.ai.core.model

import java.text.Normalizer

enum class ExerciseCategory { STRENGTH, CARDIO, MOBILITY, CORE }

enum class MovementPattern {
    HORIZONTAL_PUSH, VERTICAL_PUSH, HORIZONTAL_PULL, VERTICAL_PULL, SQUAT, HINGE, LUNGE,
    ISOLATION_UPPER, ISOLATION_LOWER, CORE, CARRY, FULL_BODY, CARDIO_STEADY, CARDIO_INTERVAL,
    PLYOMETRIC, MOBILITY, STRETCH, STABILITY, BREATHING,
}

enum class MuscleGroup {
    CHEST, LATS, UPPER_BACK, TRAPS, SHOULDERS, BICEPS, TRICEPS, FOREARMS, ABS, OBLIQUES,
    LOWER_BACK, GLUTES, QUADS, HAMSTRINGS, ADDUCTORS, HIP_ABDUCTORS, CALVES, HIP_FLEXORS, NECK,
    CARDIO, FULL_BODY,
}

enum class Measurement { REPS, DURATION }

/** Variante d'un exercice : soit un exercice du catalogue ([exerciseId]), soit une description libre ([label]). */
data class ExerciseVariant(val exerciseId: String?, val label: String?)

data class Exercise(
    val id: String,
    val nameFr: String,
    val nameEn: String,
    val description: String,
    val category: ExerciseCategory,
    val pattern: MovementPattern,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: Set<MuscleGroup>,
    /** 1 = débutant, 2 = intermédiaire, 3 = avancé. */
    val difficulty: Int,
    /** Matériel nécessaire (tous requis). Vide = poids du corps. */
    val equipment: Set<Equipment>,
    val instructions: List<String>,
    val commonMistakes: List<String>,
    val easierVariant: ExerciseVariant?,
    val harderVariant: ExerciseVariant?,
    val measurement: Measurement,
    val sets: Int,
    val repsMin: Int?,
    val repsMax: Int?,
    val durationMinSec: Int?,
    val durationMaxSec: Int?,
    val restSec: Int,
    val perSide: Boolean,
    /** Zones articulaires fortement sollicitées : sert à respecter les limitations déclarées. */
    val stressedAreas: Set<BodyArea>,
    val isCustom: Boolean = false,
) {
    fun isDoableWith(available: Set<Equipment>): Boolean = available.containsAll(equipment)

    fun conflictsWith(limitations: PhysicalLimitations): Set<BodyArea> = stressedAreas intersect limitations.areas
}

enum class EquipmentFilter { ANY, MY_EQUIPMENT, NO_EQUIPMENT }

/** Filtres de la bibliothèque. Pur Kotlin : testé sans Android. */
data class ExerciseFilter(
    val query: String = "",
    val category: ExerciseCategory? = null,
    val muscle: MuscleGroup? = null,
    val equipment: EquipmentFilter = EquipmentFilter.ANY,
    val difficulty: Int? = null,
) {
    val isActive: Boolean get() = this != ExerciseFilter()

    fun matches(e: Exercise, userEquipment: Set<Equipment>): Boolean {
        if (category != null && e.category != category) return false
        if (muscle != null && e.primaryMuscle != muscle && muscle !in e.secondaryMuscles) return false
        if (difficulty != null && e.difficulty != difficulty) return false
        when (equipment) {
            EquipmentFilter.ANY -> Unit
            EquipmentFilter.MY_EQUIPMENT -> if (!e.isDoableWith(userEquipment)) return false
            EquipmentFilter.NO_EQUIPMENT -> if (e.equipment.isNotEmpty()) return false
        }
        val q = normalize(query)
        if (q.isNotEmpty()) {
            val words = q.split(' ').filter { it.isNotBlank() }
            val haystack = normalize(e.nameFr) + " " + normalize(e.nameEn)
            if (!words.all { it in haystack }) return false
        }
        return true
    }

    /** Résultats filtrés : exercices ciblant le muscle en principal d'abord, puis ordre alphabétique. */
    fun apply(all: List<Exercise>, userEquipment: Set<Equipment>): List<Exercise> =
        all.filter { matches(it, userEquipment) }
            .sortedWith(
                compareBy<Exercise> { if (muscle != null && it.primaryMuscle != muscle) 1 else 0 }
                    .thenBy { normalize(it.nameFr) },
            )

    companion object {
        /** Minuscules sans accents, pour une recherche tolérante (« epaule » trouve « Épaule »). */
        fun normalize(text: String): String =
            Normalizer.normalize(text.lowercase().trim(), Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .replace(Regex("[^a-z0-9 ]"), " ")
                .replace(Regex(" +"), " ")
    }
}
