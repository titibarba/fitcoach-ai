package com.fitcoach.ai.di

import android.content.Context
import androidx.room.Room
import com.fitcoach.ai.core.data.CipherModule
import com.fitcoach.ai.core.data.security.AesGcmCipher
import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import com.fitcoach.ai.core.database.DatabaseModule
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.database.dao.ProfileDao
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
