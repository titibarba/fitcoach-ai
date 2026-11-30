package com.fitcoach.ai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.serialization.Serializable

/**
 * Profil de l'utilisateur (une seule ligne, id = [SINGLE_USER_ID]).
 * Les ensembles d'énumérations sont stockés en texte (noms séparés par des virgules),
 * ce qui reste lisible et stable lors des migrations.
 * [limitationsCipherText] contient les limitations physiques chiffrées (Android Keystore).
 */
@Serializable
@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Long = SINGLE_USER_ID,
    @ColumnInfo(name = "first_name") val firstName: String,
    val age: Int,
    @ColumnInfo(name = "height_cm") val heightCm: Int,
    @ColumnInfo(name = "weight_kg") val weightKg: Double,
    val sex: String,
    @ColumnInfo(name = "fitness_level") val fitnessLevel: String,
    val experience: String,
    val activities: String,
    @ColumnInfo(name = "available_days") val availableDays: String,
    @ColumnInfo(name = "sessions_per_week") val sessionsPerWeek: Int,
    @ColumnInfo(name = "session_minutes") val sessionMinutes: Int,
    val location: String,
    val equipment: String,
    @ColumnInfo(name = "preferred_types") val preferredTypes: String,
    @ColumnInfo(name = "preferred_time") val preferredTime: String,
    @ColumnInfo(name = "limitations_cipher") val limitationsCipherText: String?,
    @ColumnInfo(name = "created_at") val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at") val updatedAtEpochMs: Long,
) {
    companion object {
        const val SINGLE_USER_ID = 1L
    }
}

/** Objectif sportif, ordonné par priorité (0 = principal). */
@Serializable
@Entity(
    tableName = "fitness_goal",
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("profile_id"), Index(value = ["profile_id", "goal"], unique = true)],
)
data class FitnessGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "profile_id") val profileId: Long,
    val goal: String,
    val priority: Int,
)

data class ProfileWithGoals(
    @Embedded val profile: UserProfileEntity,
    @Relation(parentColumn = "id", entityColumn = "profile_id")
    val goals: List<FitnessGoalEntity>,
)
