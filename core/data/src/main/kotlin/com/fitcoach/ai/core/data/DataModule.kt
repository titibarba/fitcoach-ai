package com.fitcoach.ai.core.data

import com.fitcoach.ai.core.data.catalog.AssetExerciseCatalogSource
import com.fitcoach.ai.core.data.catalog.ExerciseCatalogSource
import com.fitcoach.ai.core.data.repository.ExerciseRepository
import com.fitcoach.ai.core.data.repository.OfflineExerciseRepository
import com.fitcoach.ai.core.data.repository.OfflineProfileRepository
import com.fitcoach.ai.core.data.repository.ProfileRepository
import com.fitcoach.ai.core.data.security.KeystoreSensitiveDataCipher
import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import dagger.Binds
import dagger.Provides
import java.time.Clock
import com.fitcoach.ai.core.data.repository.OfflinePlanRepository
import com.fitcoach.ai.core.data.repository.PlanRepository
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds
    @Singleton
    abstract fun bindProfileRepository(impl: OfflineProfileRepository): ProfileRepository

    @Binds
    abstract fun bindExerciseRepository(impl: OfflineExerciseRepository): ExerciseRepository

    @Binds
    abstract fun bindCatalogSource(impl: AssetExerciseCatalogSource): ExerciseCatalogSource

    @Binds
    abstract fun bindPlanRepository(impl: OfflinePlanRepository): PlanRepository

    @Binds
    abstract fun bindWorkoutRepository(impl: com.fitcoach.ai.core.data.repository.OfflineWorkoutRepository): com.fitcoach.ai.core.data.repository.WorkoutRepository

    @Binds
    abstract fun bindHistoryRepository(impl: com.fitcoach.ai.core.data.repository.OfflineHistoryRepository): com.fitcoach.ai.core.data.repository.HistoryRepository

    @Binds
    abstract fun bindRecoveryRepository(impl: com.fitcoach.ai.core.data.repository.OfflineRecoveryRepository): com.fitcoach.ai.core.data.repository.RecoveryRepository

    @Binds
    abstract fun bindPreferencesRepository(impl: com.fitcoach.ai.core.data.repository.OfflinePreferencesRepository): com.fitcoach.ai.core.data.repository.PreferencesRepository
}

@Module
@InstallIn(SingletonComponent::class)
object ClockModule {
    @Provides
    fun provideClock(): Clock = Clock.systemDefaultZone()

    @Provides
    fun provideZone(clock: Clock): java.time.ZoneId = clock.zone
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CipherModule {
    @Binds
    abstract fun bindCipher(impl: KeystoreSensitiveDataCipher): SensitiveDataCipher
}

@Module
@InstallIn(SingletonComponent::class)
abstract class HealthModule {
    @Binds
    abstract fun bindHealthDataSource(impl: com.fitcoach.ai.core.data.health.HealthConnectDataSource): com.fitcoach.ai.core.data.health.HealthDataSource
}
