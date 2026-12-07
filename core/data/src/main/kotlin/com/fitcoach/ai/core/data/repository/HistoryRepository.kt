package com.fitcoach.ai.core.data.repository

import com.fitcoach.ai.core.database.dao.TrainingDao
import com.fitcoach.ai.core.database.entity.ExerciseSetEntity
import com.fitcoach.ai.core.engine.CompletedSession
import com.fitcoach.ai.core.engine.LoggedSet
import com.fitcoach.ai.core.engine.PlannedEntry
import com.fitcoach.ai.core.engine.RecordType
import com.fitcoach.ai.core.engine.TrainingStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Entrée du journal : séance terminée ou abandonnée. */
data class HistoryEntry(
    val sessionId: Long,
    val date: LocalDate,
    val startedAtEpochMs: Long,
    val title: String,
    val activeSec: Int,
    val perceivedEffort: Int?,
    val notes: String,
    val abandoned: Boolean,
    val sets: List<LoggedSet>,
) {
    val completedSets: Int get() = sets.count { it.completed && !it.skipped }
    val exerciseCount: Int get() = sets.filter { it.completed && !it.skipped }.map { it.exerciseOrder }.distinct().size
    val volumeKg: Double get() = com.fitcoach.ai.core.engine.WorkoutProgress.volumeKg(sets)
}

data class PersonalRecordView(
    val exerciseId: String,
    val nameFr: String,
    val type: RecordType,
    val value: Double,
    val date: LocalDate,
)

interface HistoryRepository {
    /** Journal des séances, de la plus récente à la plus ancienne. */
    val history: Flow<List<HistoryEntry>>
    fun entry(sessionId: Long): Flow<HistoryEntry?>
    /** Statistiques calculées sur les séances réalisées et le calendrier. */
    val stats: Flow<TrainingStats>
    val records: Flow<List<PersonalRecordView>>
}

class OfflineHistoryRepository @Inject constructor(
    private val dao: TrainingDao,
    private val exerciseRepository: ExerciseRepository,
    private val zone: ZoneId,
) : HistoryRepository {

    private fun ExerciseSetEntity.toLogged() = LoggedSet(
        exerciseOrder, exerciseId, setNumber, reps, weightKg, durationSec, rpe, completed, skipped, painReported, techniqueDoubt,
    )

    private fun day(epochMs: Long) = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()

    override val history: Flow<List<HistoryEntry>> = combine(dao.observeFinishedSessions(), dao.observeCompletedSets()) { sessions, sets ->
        val bySession = sets.groupBy { it.sessionId }
        sessions.map { s ->
            HistoryEntry(
                s.id, day(s.startedAtEpochMs), s.startedAtEpochMs, s.title, s.activeDurationSec, s.perceivedEffort, s.notes,
                abandoned = s.status == "ABANDONED",
                sets = bySession[s.id].orEmpty().map { it.toLogged() },
            )
        }
    }

    override fun entry(sessionId: Long): Flow<HistoryEntry?> =
        combine(dao.observeSession(sessionId), dao.observeSets(sessionId)) { s, sets ->
            s?.takeIf { it.status != "IN_PROGRESS" }?.let {
                HistoryEntry(it.id, day(it.startedAtEpochMs), it.startedAtEpochMs, it.title, it.activeDurationSec, it.perceivedEffort,
                    it.notes, it.status == "ABANDONED", sets.map { e -> e.toLogged() })
            }
        }

    override val stats: Flow<TrainingStats> = combine(history, exerciseRepository.exercises, dao.observeAllSchedules()) { entries, catalog, schedules ->
        val category = catalog.associate { it.id to it.category }
        TrainingStats(
            sessions = entries.filter { !it.abandoned }.map {
                CompletedSession(it.sessionId, it.date, it.title, it.activeSec, it.perceivedEffort, it.sets)
            },
            categoryOf = { category[it] },
            planned = schedules.map { PlannedEntry(LocalDate.ofEpochDay(it.epochDay), it.status == "DONE", it.status == "SKIPPED") },
        )
    }

    override val records: Flow<List<PersonalRecordView>> = combine(dao.observeRecords(), exerciseRepository.exercises) { rows, catalog ->
        val names = catalog.associate { it.id to it.nameFr }
        rows.mapNotNull { r ->
            val type = runCatching { RecordType.valueOf(r.recordType) }.getOrNull() ?: return@mapNotNull null
            PersonalRecordView(r.exerciseId, names[r.exerciseId] ?: r.exerciseId, type, r.value, day(r.achievedAtEpochMs))
        }
    }
}
