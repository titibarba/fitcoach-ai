package com.fitcoach.ai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Exercice du catalogue (is_custom = false, mis à jour avec l'application) ou créé par l'utilisateur.
 * Listes : JSON ; ensembles d'énumérations : noms séparés par des virgules.
 */
@Serializable
@Entity(
    tableName = "exercise",
    indices = [Index("primary_muscle"), Index("category"), Index("difficulty")],
)
data class ExerciseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "name_fr") val nameFr: String,
    @ColumnInfo(name = "name_en") val nameEn: String,
    val description: String,
    val category: String,
    val pattern: String,
    @ColumnInfo(name = "primary_muscle") val primaryMuscle: String,
    @ColumnInfo(name = "secondary_muscles") val secondaryMuscles: String,
    val difficulty: Int,
    val equipment: String,
    @ColumnInfo(name = "instructions_json") val instructionsJson: String,
    @ColumnInfo(name = "mistakes_json") val mistakesJson: String,
    @ColumnInfo(name = "easier_variant_id") val easierVariantId: String?,
    @ColumnInfo(name = "easier_variant_label") val easierVariantLabel: String?,
    @ColumnInfo(name = "harder_variant_id") val harderVariantId: String?,
    @ColumnInfo(name = "harder_variant_label") val harderVariantLabel: String?,
    val measurement: String,
    val sets: Int,
    @ColumnInfo(name = "reps_min") val repsMin: Int?,
    @ColumnInfo(name = "reps_max") val repsMax: Int?,
    @ColumnInfo(name = "duration_min_sec") val durationMinSec: Int?,
    @ColumnInfo(name = "duration_max_sec") val durationMaxSec: Int?,
    @ColumnInfo(name = "rest_sec") val restSec: Int,
    @ColumnInfo(name = "per_side") val perSide: Boolean,
    @ColumnInfo(name = "stressed_areas") val stressedAreas: String,
    @ColumnInfo(name = "is_custom") val isCustom: Boolean,
    @ColumnInfo(name = "catalog_version") val catalogVersion: Int,
)
