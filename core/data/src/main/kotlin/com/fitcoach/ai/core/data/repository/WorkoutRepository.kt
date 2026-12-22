package com.fitcoach.ai.core.data.repository

import com.fitcoach.ai.core.database.dao.TrainingDao
import com.fitcoach.ai.core.database.entity.ExerciseSetEntity
import com.fitcoach.ai.core.database.entity.PersonalRecordEntity
import com.fitcoach.ai.core.database.entity.WorkoutSessionEntity
import com.fitcoach.ai.core.engine.LoggedSet
import com.fitcoach.ai.core.engine.PersonalRecords
import com.fitcoach.ai.core.engine.PrescribedExercise
import com.fitcoach.ai.core.engine.ProgressionDecision
import com.fitcoach.ai.core.engine.ProgressionEngine
import com.fitcoach.ai.core.engine.RecordCandidate
import com.fitcoach.ai.core.engine.SessionFlags
import com.fitcoach.ai.core.engine.SessionPrescription
import com.fitcoach.ai.core.engine.SetResult
import com.fitcoach.ai.core.engine.WorkoutPosition
import com.fitcoach.ai.core.engine.WorkoutProgress
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveWorkout(
    val sessionId: Long,
    val scheduleId: Long?,
    val title: String,
    val prescription: SessionPrescription,
    val sets: List<LoggedSet>,
    val startedAtEpochMs: Long,
    val accumulatedActiveSec: Int,
    val activeSinceEpochMs: Long?,
    val restEndsAtEpochMs: Long?,
    val pausedRestRemainingSec: Int?,
) {
    val paused: Boolean get() = activeSinceEpochMs == null
    val position: WorkoutPosition? get() = WorkoutProgress.position(prescription, sets)
    val current: PrescribedExercise? get() = position?.let { prescription.exercises[it.exerciseIndex] }
    fun activeSeconds(nowMs: Long) = WorkoutProgress.activeSeconds(accumulatedActiveSec, activeSinceEpochMs, nowMs)
    fun restRemaining(nowMs: Long) =
        if (paused) pausedRestRemainingSec ?: 0 else WorkoutProgress.restRemaining(restEndsAtEpochMs, nowMs)
}

data class WorkoutSummary(
    val sessionId: Long,
    val title: String,
    val activeSec: Int,
    val completedSets: Int,
    val skippedSets: Int,
    val volumeKg: Double,
    val newRecords: List<RecordCandidate>,
)

/** Saisie d'une série. */
data class SetInput(
    val reps: Int? = null,
    val weightKg: Double? = null,
    val durationSec: Int? = null,
    val rpe: Int? = null,
    val painReported: Boolean = false,
    val techniqueDoubt: Boolean = false,
)

interface WorkoutRepository {
    val activeWorkout: Flow<ActiveWorkout?>
    /** Démarre la séance planifiée (ou reprend celle en cours, une seule à la fois). */
    suspend fun start(scheduleId: Long): Long
    suspend fun logSet(input: SetInput)
    /** [painReported] : l'exercice est passé à cause d'une douleur (bloque la progression suivante). */
    suspend fun skipCurrentExercise(painReported: Boolean = false)
    suspend fun replaceCurrentExercise(exerciseId: String, nameFr: String)
    suspend fun extendRest(seconds: Int)
    suspend fun skipRest()
    suspend fun pause()
    suspend fun resume()
    suspend fun finish(perceivedEffort: Int?, notes: String): WorkoutSummary?
    suspend fun abandon()
    /** Recommandation de charge et de répétitions à partir de l'historique réel. */
    suspend fun recommendation(exercise: PrescribedExercise, currentSessionId: Long): ProgressionDecision?
}

@Singleton
class OfflineWorkoutRepository @Inject constructor(
    private val dao: TrainingDao,
    private val planRepository: PlanRepository,
    private val exerciseRepository: ExerciseRepository,
    private val clock: Clock,
    private val recoveryRepository: RecoveryRepository,
) : WorkoutRepository {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()

    private fun now() = clock.millis()

    private fun ExerciseSetEntity.toLogged() = LoggedSet(
        exerciseOrder, exerciseId, setNumber, reps, weightKg, durationSec, rpe, completed, skipped, painReported, techniqueDoubt,
    )

    private fun WorkoutSessionEntity.prescription(): SessionPrescription? =
        runCatching { json.decodeFromString(SessionPrescription.serializer(), prescriptionJson) }.getOrNull()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val activeWorkout: Flow<ActiveWorkout?> = dao.observeActiveSession().flatMapLatest { s ->
        val p = s?.prescription()
        if (s == null || p == null) flowOf(null)
        else dao.observeSets(s.id).map { rows ->
            ActiveWorkout(
                s.id, s.scheduleId, s.title, p, rows.map { it.toLogged() }, s.startedAtEpochMs,
                s.accumulatedActiveSec, s.activeSinceEpochMs, s.restEndsAtEpochMs, s.pausedRestRemainingSec,
            )
        }
    }

    private suspend fun active(): WorkoutSessionEntity? = dao.getActiveSession()

    override suspend fun start(scheduleId: Long): Long = mutex.withLock {
        active()?.let { return it.id }
        val schedule = planRepository.session(scheduleId).first() ?: error("Séance introuvable")
        dao.insertSession(
            WorkoutSessionEntity(
                scheduleId = scheduleId,
                title = schedule.prescription.title,
                startedAtEpochMs = now(),
                endedAtEpochMs = null,
                activeDurationSec = 0,
                perceivedEffort = null,
                notes = "",
                status = "IN_PROGRESS",
                prescriptionJson = json.encodeToString(SessionPrescription.serializer(), schedule.prescription),
                activeSinceEpochMs = now(),
            ),
        )
    }

    override suspend fun logSet(input: SetInput) = mutex.withLock {
        val s = active() ?: return@withLock
        val p = s.prescription() ?: return@withLock
        val logged = dao.setsForSession(s.id).map { it.toLogged() }
        val pos = WorkoutProgress.position(p, logged) ?: return@withLock
        val ex = p.exercises[pos.exerciseIndex]
        dao.insertSet(
            ExerciseSetEntity(
                sessionId = s.id, exerciseId = ex.exerciseId, exerciseOrder = pos.exerciseIndex, setNumber = pos.setNumber,
                reps = input.reps, weightKg = input.weightKg, durationSec = input.durationSec, distanceM = null, rpe = input.rpe,
                completed = true, completedAtEpochMs = now(), painReported = input.painReported, techniqueDoubt = input.techniqueDoubt,
            ),
        )
        // Repos après chaque série, sauf après la dernière série de la séance.
        val next = WorkoutProgress.position(p, logged + LoggedSet(pos.exerciseIndex, ex.exerciseId, pos.setNumber, null, null, null, null, true, false))
        val rest = if (next == null) 0 else if (next.exerciseIndex == pos.exerciseIndex) ex.restSec else minOf(ex.restSec, 60)
        dao.updateSession(
            if (s.activeSinceEpochMs == null) s.copy(pausedRestRemainingSec = rest.takeIf { it > 0 })
            else s.copy(restEndsAtEpochMs = if (rest > 0) now() + rest * 1000L else null),
        )
    }

    override suspend fun skipCurrentExercise(painReported: Boolean) = mutex.withLock {
        val s = active() ?: return@withLock
        val p = s.prescription() ?: return@withLock
        val pos = WorkoutProgress.position(p, dao.setsForSession(s.id).map { it.toLogged() }) ?: return@withLock
        val ex = p.exercises[pos.exerciseIndex]
        (pos.setNumber..ex.sets).forEach { n ->
            dao.insertSet(
                ExerciseSetEntity(
                    sessionId = s.id, exerciseId = ex.exerciseId, exerciseOrder = pos.exerciseIndex, setNumber = n,
                    reps = null, weightKg = null, durationSec = null, distanceM = null, rpe = null,
                    completed = false, skipped = true, completedAtEpochMs = now(), painReported = painReported,
                ),
            )
        }
        dao.updateSession(s.copy(restEndsAtEpochMs = null, pausedRestRemainingSec = null))
    }

    override suspend fun replaceCurrentExercise(exerciseId: String, nameFr: String) = mutex.withLock {
        val s = active() ?: return@withLock
        val p = s.prescription() ?: return@withLock
        val pos = WorkoutProgress.position(p, dao.setsForSession(s.id).map { it.toLogged() }) ?: return@withLock
        val replacement = exerciseRepository.exercise(exerciseId).first() ?: return@withLock
        val old = p.exercises[pos.exerciseIndex]
        val updated = old.copy(
            exerciseId = replacement.id,
            nameFr = nameFr,
            perSide = replacement.perSide,
            // Même volume ; la mesure suit le nouvel exercice (répétitions ou durée).
            repsMin = if (replacement.durationMinSec == null) old.repsMin ?: replacement.repsMin else null,
            repsMax = if (replacement.durationMinSec == null) old.repsMax ?: replacement.repsMax else null,
            durationSec = if (replacement.durationMinSec != null) old.durationSec ?: replacement.durationMinSec else null,
            note = "Remplace : ${old.nameFr}",
        )
        val newPrescription = p.copy(exercises = p.exercises.toMutableList().also { it[pos.exerciseIndex] = updated })
        dao.updateSession(s.copy(prescriptionJson = json.encodeToString(SessionPrescription.serializer(), newPrescription)))
    }

    override suspend fun extendRest(seconds: Int) = mutex.withLock {
        val s = active() ?: return@withLock
        if (s.activeSinceEpochMs == null) {
            dao.updateSession(s.copy(pausedRestRemainingSec = (s.pausedRestRemainingSec ?: 0) + seconds))
        } else {
            val base = maxOf(s.restEndsAtEpochMs ?: now(), now())
            dao.updateSession(s.copy(restEndsAtEpochMs = base + seconds * 1000L))
        }
    }

    override suspend fun skipRest() = mutex.withLock {
        val s = active() ?: return@withLock
        dao.updateSession(s.copy(restEndsAtEpochMs = null, pausedRestRemainingSec = null))
    }

    override suspend fun pause() = mutex.withLock {
        val s = active() ?: return@withLock
        val since = s.activeSinceEpochMs ?: return@withLock
        val remaining = WorkoutProgress.restRemaining(s.restEndsAtEpochMs, now())
        dao.updateSession(
            s.copy(
                accumulatedActiveSec = WorkoutProgress.activeSeconds(s.accumulatedActiveSec, since, now()),
                activeSinceEpochMs = null,
                restEndsAtEpochMs = null,
                pausedRestRemainingSec = remaining.takeIf { it > 0 },
            ),
        )
    }

    override suspend fun resume() = mutex.withLock {
        val s = active() ?: return@withLock
        if (s.activeSinceEpochMs != null) return@withLock
        dao.updateSession(
            s.copy(
                activeSinceEpochMs = now(),
                restEndsAtEpochMs = s.pausedRestRemainingSec?.let { now() + it * 1000L },
                pausedRestRemainingSec = null,
            ),
        )
    }

    override suspend fun finish(perceivedEffort: Int?, notes: String): WorkoutSummary? = mutex.withLock {
        val s = active() ?: return@withLock null
        val activeSec = WorkoutProgress.activeSeconds(s.accumulatedActiveSec, s.activeSinceEpochMs, now())
        val sets = dao.setsForSession(s.id).map { it.toLogged() }
        dao.updateSession(
            s.copy(
                status = "COMPLETED", endedAtEpochMs = now(), activeDurationSec = activeSec,
                accumulatedActiveSec = activeSec, activeSinceEpochMs = null, restEndsAtEpochMs = null,
                pausedRestRemainingSec = null, perceivedEffort = perceivedEffort?.coerceIn(1, 10), notes = notes.trim().take(1000),
            ),
        )
        s.scheduleId?.let { planRepository.setStatus(it, ScheduleStatus.DONE) }
        val records = updateRecords(s.id, sets)
        WorkoutSummary(
            s.id, s.title, activeSec,
            completedSets = sets.count { it.completed && !it.skipped },
            skippedSets = sets.count { it.skipped },
            volumeKg = WorkoutProgress.volumeKg(sets),
            newRecords = records,
        )
    }

    private suspend fun updateRecords(sessionId: Long, sets: List<LoggedSet>): List<RecordCandidate> {
        val improved = mutableListOf<RecordCandidate>()
        sets.map { it.exerciseId }.distinct().forEach { id ->
            val exercise = exerciseRepository.exercise(id).first() ?: return@forEach
            PersonalRecords.candidates(exercise, sets).forEach { c ->
                val existing = dao.getRecord(c.exerciseId, c.type.name)
                if (existing == null || c.value > existing.value) {
                    dao.upsertRecord(
                        PersonalRecordEntity(
                            id = existing?.id ?: 0, exerciseId = c.exerciseId, recordType = c.type.name,
                            value = c.value, achievedAtEpochMs = now(), sessionId = sessionId,
                        ),
                    )
                    // Le premier enregistrement n'est pas présenté comme un « record battu ».
                    if (existing != null) improved += c
                }
            }
        }
        return improved
    }

    override suspend fun abandon() = mutex.withLock {
        val s = active() ?: return@withLock
        val activeSec = WorkoutProgress.activeSeconds(s.accumulatedActiveSec, s.activeSinceEpochMs, now())
        dao.updateSession(
            s.copy(status = "ABANDONED", endedAtEpochMs = now(), activeDurationSec = activeSec, activeSinceEpochMs = null,
                restEndsAtEpochMs = null, pausedRestRemainingSec = null),
        )
    }

    override suspend fun recommendation(exercise: PrescribedExercise, currentSessionId: Long): ProgressionDecision? {
        val repsMin = exercise.repsMin ?: return null
        val repsMax = exercise.repsMax ?: repsMin
        val model = exerciseRepository.exercise(exercise.exerciseId).first() ?: return null
        val sessions = dao.recentSessionsWithExercise(exercise.exerciseId, currentSessionId, 2)
        val last = sessions.getOrNull(0)?.let { dao.setsOf(it, exercise.exerciseId) }.orEmpty()
        val previous = sessions.getOrNull(1)?.let { dao.setsOf(it, exercise.exerciseId) }.orEmpty()
        val missedBefore = previous.isNotEmpty() && previous.any { (it.reps ?: 0) < repsMin }
        return ProgressionEngine.decide(
            exercise = model,
            repsMin = repsMin,
            repsMax = repsMax,
            lastSession = last.map { SetResult(it.reps ?: 0, it.weightKg, it.rpe, it.completed) },
            flags = SessionFlags(painReported = last.any { it.painReported }, techniqueDoubt = last.any { it.techniqueDoubt }),
            consecutiveMisses = if (missedBefore) 1 else 0,
            // Forme du jour (ressenti et mesures) : jamais d'augmentation si la récupération est douteuse.
            readiness = recoveryRepository.todayReadiness() ?: com.fitcoach.ai.core.engine.Readiness.GOOD,
        )
    }
}
