package com.fitcoach.ai.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.fitcoach.ai.core.database.entity.ExerciseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercise")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise WHERE id = :id")
    fun observeById(id: String): Flow<ExerciseEntity?>

    @Query("SELECT * FROM exercise WHERE id = :id")
    suspend fun getById(id: String): ExerciseEntity?

    @Query("SELECT COUNT(*) FROM exercise WHERE is_custom = 0 AND catalog_version = :version")
    suspend fun countCatalogAtVersion(version: Int): Int

    @Query("SELECT id FROM exercise WHERE is_custom = 0")
    suspend fun catalogIds(): List<String>

    /** Exercices du catalogue encore référencés par l'historique (ne doivent pas être supprimés). */
    @Query("SELECT DISTINCT exercise_id FROM exercise_set")
    suspend fun referencedIds(): List<String>

    @Upsert
    suspend fun upsertAll(exercises: List<ExerciseEntity>)

    @Query("DELETE FROM exercise WHERE id IN (:ids) AND is_custom = 0")
    suspend fun deleteCatalogExercises(ids: List<String>)

    /** Met à jour le catalogue en conservant les exercices personnels et ceux utilisés dans l'historique. */
    @Transaction
    suspend fun replaceCatalog(exercises: List<ExerciseEntity>) {
        upsertAll(exercises)
        val newIds = exercises.map { it.id }.toSet()
        val protected = referencedIds().toSet()
        val stale = catalogIds().filter { it !in newIds && it !in protected }
        if (stale.isNotEmpty()) deleteCatalogExercises(stale)
    }
}
