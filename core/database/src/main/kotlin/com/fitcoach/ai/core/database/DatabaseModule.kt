package com.fitcoach.ai.core.database

import android.content.Context
import androidx.room.Room
import com.fitcoach.ai.core.database.dao.ExerciseDao
import com.fitcoach.ai.core.database.dao.ExportDao
import com.fitcoach.ai.core.database.dao.ProfileDao
import com.fitcoach.ai.core.database.dao.TrainingDao
import com.fitcoach.ai.core.database.dao.UserPreferencesDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FitCoachDatabase =
        Room.databaseBuilder(context, FitCoachDatabase::class.java, FitCoachDatabase.NAME)
            .addMigrations(*DatabaseMigrations.ALL)
            .build()

    @Provides
    fun provideProfileDao(db: FitCoachDatabase): ProfileDao = db.profileDao()

    @Provides
    fun provideExerciseDao(db: FitCoachDatabase): ExerciseDao = db.exerciseDao()

    @Provides
    fun provideTrainingDao(db: FitCoachDatabase): TrainingDao = db.trainingDao()

    @Provides
    fun provideUserPreferencesDao(db: FitCoachDatabase): UserPreferencesDao = db.userPreferencesDao()

    @Provides
    fun provideExportDao(db: FitCoachDatabase): ExportDao = db.exportDao()
}
