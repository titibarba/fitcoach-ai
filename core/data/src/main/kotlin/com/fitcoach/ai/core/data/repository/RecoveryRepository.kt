package com.fitcoach.ai.core.data.repository

import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import com.fitcoach.ai.core.database.dao.TrainingDao
import com.fitcoach.ai.core.database.entity.RecoveryLogEntity
import com.fitcoach.ai.core.engine.DailyCheckIn
import com.fitcoach.ai.core.engine.ObjectiveDay
import com.fitcoach.ai.core.engine.Readiness
import com.fitcoach.ai.core.engine.RecoveryAnalyzer
import com.fitcoach.ai.core.engine.RecoveryDayInput
import com.fitcoach.ai.core.engine.RecoveryReport
import com.fitcoach.ai.core.engine.WarningSymptom
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Un jour du journal de récupération, notes et symptômes déchiffrés. */
data class RecoveryDay(
    val date: LocalDate,
    val checkIn: DailyCheckIn?,
    val restingHeartRate: Int?,
    val sleepMinutes: Int?,
    val notes: String?,
    val fromHealthConnect: Boolean,
) {
    fun toInput() = RecoveryDayInput(date, checkIn, restingHeartRate, sleepMinutes)
}

data class RecoveryOverview(
    val today: LocalDate,
    val todayEntry: RecoveryDay?,
    val report: RecoveryReport,
    /** 30 derniers jours (aujourd'hui compris), du plus ancien au plus récent. */
    val days: List<RecoveryDay>,
)

interface RecoveryRepository {
    val overview: Flow<RecoveryOverview>
    suspend fun saveCheckIn(checkIn: DailyCheckIn, notes: String?)
    /** Fusionne des mesures importées sans écraser le ressenti saisi. */
    suspend fun importObjective(days: List<ObjectiveDay>)
    /** Retrait du consentement : supprime toutes les mesures importées (le ressenti saisi est conservé). */
    suspend fun deleteImported()
    /** État du jour pour la progression des charges (null si rien n'est renseigné). */
    suspend fun todayReadiness(): Readiness?
}

@Singleton
class OfflineRecoveryRepository @Inject constructor(
    private val dao: TrainingDao,
    private val cipher: SensitiveDataCipher,
    private val clock: Clock,
) : RecoveryRepository {

    private val mutex = Mutex()
    private fun today() = LocalDate.now(clock)

    override val overview: Flow<RecoveryOverview> =
        // La date est figée à l'abonnement ; l'écran se réabonne à chaque ouverture.
        kotlinx.coroutines.flow.flow {
            val today = today()
            emitAll(
                dao.observeRecoveryLogs(today.minusDays(RecoveryAnalyzer.BASELINE_WINDOW_DAYS.toLong()).toEpochDay(), today.toEpochDay())
                    .map { rows ->
                        val days = rows.map { it.toModel() }
                        RecoveryOverview(
                            today = today,
                            todayEntry = days.lastOrNull { it.date == today },
                            report = RecoveryAnalyzer.analyze(days.map { it.toInput() }, today),
                            days = days.filter { it.date > today.minusDays(30) },
                        )
                    },
            )
        }

    override suspend fun saveCheckIn(checkIn: DailyCheckIn, notes: String?) = mutex.withLock {
        val day = today().toEpochDay()
        val existing = dao.recoveryLog(day)
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        dao.upsertRecoveryLog(
            RecoveryLogEntity(
                id = existing?.id ?: 0,
                epochDay = day,
                sleepQuality = checkIn.sleepQuality,
                fatigue = checkIn.fatigue,
                soreness = checkIn.soreness,
                energy = checkIn.energy,
                motivation = checkIn.motivation,
                restingHeartRate = existing?.restingHeartRate,
                sleepMinutes = existing?.sleepMinutes,
                notesCipherText = cleanNotes?.let { cipher.encrypt(it) },
                source = if (existing?.restingHeartRate != null || existing?.sleepMinutes != null) SOURCE_BOTH else SOURCE_MANUAL,
                symptomsCipherText = checkIn.symptoms.takeIf { it.isNotEmpty() }
                    ?.let { cipher.encrypt(it.joinToString(",") { s -> s.name }) },
            ),
        )
    }

    override suspend fun importObjective(days: List<ObjectiveDay>) = mutex.withLock {
        for (d in days) {
            if (d.restingHeartRate == null && d.sleepMinutes == null) continue
            val existing = dao.recoveryLog(d.date.toEpochDay())
            val manual = existing != null && existing.hasCheckIn()
            dao.upsertRecoveryLog(
                (existing ?: RecoveryLogEntity(
                    epochDay = d.date.toEpochDay(), sleepQuality = null, fatigue = null, soreness = null, energy = null,
                    motivation = null, restingHeartRate = null, sleepMinutes = null, notesCipherText = null, source = SOURCE_HEALTH,
                )).copy(
                    restingHeartRate = d.restingHeartRate ?: existing?.restingHeartRate,
                    sleepMinutes = d.sleepMinutes ?: existing?.sleepMinutes,
                    source = if (manual) SOURCE_BOTH else SOURCE_HEALTH,
                ),
            )
        }
    }

    override suspend fun deleteImported() = mutex.withLock {
        for (row in dao.recoveryLogs(0, Long.MAX_VALUE / 2)) {
            if (row.restingHeartRate == null && row.sleepMinutes == null) continue
            if (row.hasCheckIn() || row.notesCipherText != null) {
                dao.upsertRecoveryLog(row.copy(restingHeartRate = null, sleepMinutes = null, source = SOURCE_MANUAL))
            } else {
                dao.deleteRecoveryLog(row.id)
            }
        }
    }

    override suspend fun todayReadiness(): Readiness? {
        val today = today()
        val rows = dao.recoveryLogs(today.minusDays(RecoveryAnalyzer.BASELINE_WINDOW_DAYS.toLong()).toEpochDay(), today.toEpochDay())
        return RecoveryAnalyzer.analyze(rows.map { it.toModel().toInput() }, today).readiness
    }

    private fun RecoveryLogEntity.hasCheckIn() =
        listOf(sleepQuality, fatigue, soreness, energy, motivation).any { it != null } || symptomsCipherText != null

    private fun RecoveryLogEntity.toModel(): RecoveryDay {
        val symptoms = symptomsCipherText?.let { cipher.decrypt(it) }.orEmpty()
            .split(',').mapNotNull { n -> WarningSymptom.entries.firstOrNull { it.name == n } }.toSet()
        val hasCheckIn = hasCheckIn()
        return RecoveryDay(
            date = LocalDate.ofEpochDay(epochDay),
            checkIn = if (hasCheckIn) DailyCheckIn(sleepQuality, fatigue, soreness, energy, motivation, symptoms) else null,
            restingHeartRate = restingHeartRate,
            sleepMinutes = sleepMinutes,
            notes = notesCipherText?.let { cipher.decrypt(it) },
            fromHealthConnect = source != SOURCE_MANUAL,
        )
    }

    companion object {
        const val SOURCE_MANUAL = "MANUAL"
        const val SOURCE_HEALTH = "HEALTH_CONNECT"
        const val SOURCE_BOTH = "MANUAL+HEALTH_CONNECT"
    }
}
