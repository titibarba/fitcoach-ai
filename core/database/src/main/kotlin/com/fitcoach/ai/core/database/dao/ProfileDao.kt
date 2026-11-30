package com.fitcoach.ai.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.fitcoach.ai.core.database.entity.FitnessGoalEntity
import com.fitcoach.ai.core.database.entity.ProfileWithGoals
import com.fitcoach.ai.core.database.entity.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {

    @Transaction
    @Query("SELECT * FROM user_profile WHERE id = :id")
    fun observeProfile(id: Long = UserProfileEntity.SINGLE_USER_ID): Flow<ProfileWithGoals?>

    @Transaction
    @Query("SELECT * FROM user_profile WHERE id = :id")
    suspend fun getProfile(id: Long = UserProfileEntity.SINGLE_USER_ID): ProfileWithGoals?

    @Upsert
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("DELETE FROM fitness_goal WHERE profile_id = :profileId")
    suspend fun deleteGoals(profileId: Long)

    @Upsert
    suspend fun insertGoals(goals: List<FitnessGoalEntity>)

    /** Remplace atomiquement le profil et ses objectifs. */
    @Transaction
    suspend fun saveProfileWithGoals(profile: UserProfileEntity, goals: List<FitnessGoalEntity>) {
        upsertProfile(profile)
        deleteGoals(profile.id)
        insertGoals(goals)
    }

    @Query("DELETE FROM user_profile")
    suspend fun deleteAll()
}
