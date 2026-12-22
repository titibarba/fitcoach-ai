package com.fitcoach.ai.core.data.health

import android.content.Context
import androidx.activity.result.contract.ActivityResultContract
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.fitcoach.ai.core.engine.HealthAggregation
import com.fitcoach.ai.core.engine.ObjectiveDay
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.reflect.KClass

enum class HealthAvailability {
    AVAILABLE,
    /** Application Health Connect absente ou à mettre à jour (Android 13 et moins). */
    NEEDS_INSTALL,
    NOT_SUPPORTED,
}

/** Accès en lecture seule aux données de santé de l'appareil. L'application n'écrit jamais dans Health Connect. */
interface HealthDataSource {
    /** Permissions demandées : FC au repos et sommeil, en lecture uniquement. */
    val permissions: Set<String>
    fun availability(): HealthAvailability
    suspend fun grantedPermissions(): Set<String>
    fun permissionContract(): ActivityResultContract<Set<String>, Set<String>>
    suspend fun read(from: Instant, to: Instant, zone: ZoneId): List<ObjectiveDay>
    /** Retire toutes les autorisations accordées à l'application. */
    suspend fun revokeAll()
}

@Singleton
class HealthConnectDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
) : HealthDataSource {

    override val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
    )

    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

    override fun availability(): HealthAvailability = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.NEEDS_INSTALL
        else -> if (android.os.Build.VERSION.SDK_INT < 34) HealthAvailability.NEEDS_INSTALL else HealthAvailability.NOT_SUPPORTED
    }

    override suspend fun grantedPermissions(): Set<String> =
        if (availability() == HealthAvailability.AVAILABLE) client.permissionController.getGrantedPermissions() else emptySet()

    override fun permissionContract(): ActivityResultContract<Set<String>, Set<String>> =
        PermissionController.createRequestPermissionResultContract()

    override suspend fun read(from: Instant, to: Instant, zone: ZoneId): List<ObjectiveDay> {
        val granted = grantedPermissions()
        val range = TimeRangeFilter.between(from, to)
        val hr = if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
            readAll(RestingHeartRateRecord::class, range).map { HealthAggregation.HeartRateSample(it.time, it.beatsPerMinute.toInt()) }
        } else emptyList()
        val sleep = if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            readAll(SleepSessionRecord::class, range).map { HealthAggregation.SleepSession(it.startTime, it.endTime) }
        } else emptyList()
        return HealthAggregation.daily(hr, sleep, zone)
    }

    private suspend fun <T : Record> readAll(type: KClass<T>, range: TimeRangeFilter): List<T> {
        val out = mutableListOf<T>()
        var token: String? = null
        do {
            val response = client.readRecords(ReadRecordsRequest(type, range, pageToken = token))
            out += response.records
            token = response.pageToken
        } while (token != null && out.size < 5_000)
        return out
    }

    override suspend fun revokeAll() {
        if (availability() == HealthAvailability.AVAILABLE) client.permissionController.revokeAllPermissions()
    }
}
