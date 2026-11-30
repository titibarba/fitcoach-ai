package com.fitcoach.ai.core.data.repository

import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import com.fitcoach.ai.core.database.dao.ProfileDao
import com.fitcoach.ai.core.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

interface ProfileRepository {
    /** Émet null tant qu'aucun profil n'a été créé. */
    val profile: Flow<UserProfile?>
    suspend fun saveProfile(profile: UserProfile)
}

class OfflineProfileRepository @Inject constructor(
    private val dao: ProfileDao,
    cipher: SensitiveDataCipher,
) : ProfileRepository {

    private val mapper = ProfileMapper(cipher)

    override val profile: Flow<UserProfile?> = dao.observeProfile()
        .map { row -> row?.let(mapper::toModel) }
        .distinctUntilChanged()

    override suspend fun saveProfile(profile: UserProfile) {
        val (entity, goals) = mapper.toEntities(profile)
        dao.saveProfileWithGoals(entity, goals)
    }
}
