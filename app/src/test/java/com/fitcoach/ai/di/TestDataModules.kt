package com.fitcoach.ai.di

import android.content.Context
import androidx.room.Room
import com.fitcoach.ai.core.data.CipherModule
import com.fitcoach.ai.core.data.security.AesGcmCipher
import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import com.fitcoach.ai.core.database.DatabaseModule
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.database.dao.ExerciseDao
import com.fitcoach.ai.core.database.dao.ExportDao
import com.fitcoach.ai.core.database.dao.ProfileDao
import com.fitcoach.ai.core.database.dao.TrainingDao
import com.fitcoach.ai.core.database.dao.UserPreferencesDao
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.crypto.KeyGenerator
import javax.inject.Singleton

/** Base Room en mémoire, propre à chaque test. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class])
object TestDatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FitCoachDatabase =
        Room.inMemoryDatabaseBuilder(context, FitCoachDatabase::class.java).build()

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

/** L'Android Keystore n'existe pas sous Robolectric : même algorithme avec une clé JCE. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [CipherModule::class])
object TestCipherModule {
    @Provides
    @Singleton
    fun provideCipher(): SensitiveDataCipher {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        return AesGcmCipher({ key })
    }
}

/** Health Connect n'existe pas sous Robolectric : source simulée, pilotée par les tests. */
class FakeHealthDataSource : com.fitcoach.ai.core.data.health.HealthDataSource {
    var available = com.fitcoach.ai.core.data.health.HealthAvailability.AVAILABLE
    var granted: Set<String> = emptySet()
    /** Autorisations accordées quand l'écran les demande. */
    var grantOnRequest: Set<String> = permissions
    var data: List<com.fitcoach.ai.core.engine.ObjectiveDay> = emptyList()
    var revoked = false
    override val permissions: Set<String> get() = setOf("fc_repos", "sommeil")
    override fun availability() = available
    override suspend fun grantedPermissions() = granted
    override fun permissionContract() = object : androidx.activity.result.contract.ActivityResultContract<Set<String>, Set<String>>() {
        override fun createIntent(context: android.content.Context, input: Set<String>) = android.content.Intent("fitcoach.test.HEALTH")
        override fun parseResult(resultCode: Int, intent: android.content.Intent?) = granted
        override fun getSynchronousResult(context: android.content.Context, input: Set<String>) =
            SynchronousResult(grantOnRequest.also { granted = it })
    }
    override suspend fun read(from: java.time.Instant, to: java.time.Instant, zone: java.time.ZoneId) = data
    override suspend fun revokeAll() { revoked = true; granted = emptySet() }
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [com.fitcoach.ai.core.data.HealthModule::class])
object TestHealthModule {
    @Provides
    @Singleton
    fun provideFake(): FakeHealthDataSource = FakeHealthDataSource()

    @Provides
    fun provideSource(fake: FakeHealthDataSource): com.fitcoach.ai.core.data.health.HealthDataSource = fake
}
