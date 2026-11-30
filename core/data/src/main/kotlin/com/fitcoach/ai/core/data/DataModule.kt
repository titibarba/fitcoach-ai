package com.fitcoach.ai.core.data

import com.fitcoach.ai.core.data.repository.OfflineProfileRepository
import com.fitcoach.ai.core.data.repository.ProfileRepository
import com.fitcoach.ai.core.data.security.KeystoreSensitiveDataCipher
import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import dagger.Binds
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
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CipherModule {
    @Binds
    abstract fun bindCipher(impl: KeystoreSensitiveDataCipher): SensitiveDataCipher
}
