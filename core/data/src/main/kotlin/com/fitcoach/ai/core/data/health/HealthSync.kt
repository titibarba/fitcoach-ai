package com.fitcoach.ai.core.data.health

import com.fitcoach.ai.core.data.repository.PreferencesRepository
import com.fitcoach.ai.core.data.repository.RecoveryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SyncResult {
    data object NotConsented : SyncResult
    data object Unavailable : SyncResult
    data object MissingPermissions : SyncResult
    data class Imported(val days: Int) : SyncResult
    data object Failed : SyncResult
}

/** Importe les 30 derniers jours de mesures, uniquement avec le consentement et les autorisations. */
@Singleton
class HealthSync @Inject constructor(
    private val source: HealthDataSource,
    private val preferences: PreferencesRepository,
    private val recovery: RecoveryRepository,
    private val clock: Clock,
) {
    suspend fun sync(): SyncResult {
        if (!preferences.preferences.first().healthConnectConsent) return SyncResult.NotConsented
        if (source.availability() != HealthAvailability.AVAILABLE) return SyncResult.Unavailable
        return try {
            if (source.grantedPermissions().intersect(source.permissions).isEmpty()) return SyncResult.MissingPermissions
            val now = clock.instant()
            val days = source.read(now.minus(Duration.ofDays(30)), now, clock.zone)
            recovery.importObjective(days)
            SyncResult.Imported(days.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Health Connect peut refuser la lecture (quota, autorisation retirée entre-temps).
            SyncResult.Failed
        }
    }

    /** Retrait du consentement : autorisations retirées et mesures importées supprimées. */
    suspend fun disconnect() {
        preferences.setHealthConnectConsent(false)
        runCatching { source.revokeAll() }
        recovery.deleteImported()
    }
}
