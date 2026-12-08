package com.fitcoach.ai.core.data.repository

import com.fitcoach.ai.core.database.dao.TrainingDao
import com.fitcoach.ai.core.database.entity.WorkoutPlanEntity
import com.fitcoach.ai.core.database.entity.WorkoutScheduleEntity
import com.fitcoach.ai.core.engine.PlanGenerator
import com.fitcoach.ai.core.engine.PlanParameters
import com.fitcoach.ai.core.engine.Readiness
import com.fitcoach.ai.core.engine.SessionAdapter
import com.fitcoach.ai.core.engine.SessionFocus
import com.fitcoach.ai.core.engine.SessionPrescription
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import com.fitcoach.ai.core.model.UserProfile
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

enum class ScheduleStatus { PLANNED, DONE, SKIPPED, MOVED }

data class ScheduledSession(
    val id: Long,
    val planId: Long,
    val date: LocalDate,
    val prescription: SessionPrescription,
    val status: ScheduleStatus,
    val movedFrom: LocalDate?,
)

data class ActivePlan(
    val id: Long,
    val name: String,
    val startDate: LocalDate,
    val weeks: Int,
    val createdAtEpochMs: Long,
    val parameters: PlanParameters?,
    val sessions: List<ScheduledSession>,
) {
    val endDate: LocalDate get() = startDate.plusWeeks(weeks.toLong()).minusDays(1)

    /** Semaine courante du bloc (1 à [weeks]), ou null si la date est hors du bloc. */
    fun weekOf(date: LocalDate): Int? {
        if (date.isBefore(startDate) || date.isAfter(endDate)) return null
        return ((date.toEpochDay() - startDate.toEpochDay()) / 7).toInt() + 1
    }

    fun nextSession(today: LocalDate): ScheduledSession? =
        sessions.filter { !it.date.isBefore(today) && it.status == ScheduleStatus.PLANNED }.minByOrNull { it.date }
}

enum class MoveResult { MOVED, DAY_TAKEN, IN_THE_PAST, NOT_FOUND, NOT_MOVABLE }

sealed interface GenerationResult {
    data class Generated(val planId: Long, val sessions: Int) : GenerationResult
    data object NoProfile : GenerationResult
}

interface PlanRepository {
    val activePlan: Flow<ActivePlan?>
    fun session(id: Long): Flow<ScheduledSession?>
    suspend fun generatePlan(startDate: LocalDate? = null): GenerationResult
    /** Génère à partir d'un profil fourni (utile avant qu'il soit enregistré). */
    suspend fun generatePlanFor(profile: UserProfile, startDate: LocalDate? = null): GenerationResult.Generated
    suspend fun moveSession(id: Long, newDate: LocalDate): MoveResult
    suspend fun setStatus(id: Long, status: ScheduleStatus)
    suspend fun adaptDuration(id: Long, minutes: Int)
    /** Retourne false si l'état signalé impose de ne pas s'entraîner (la séance est alors marquée sautée). */
    suspend fun adaptForReadiness(id: Long, readiness: Readiness): Boolean
    /** Remplace un exercice d'une séance planifiée (même dose). Retourne false si impossible. */
    suspend fun replaceExercise(id: Long, exerciseId: String, replacementId: String): Boolean
}

@Singleton
class OfflinePlanRepository @Inject constructor(
    private val dao: TrainingDao,
    private val profileRepository: ProfileRepository,
    private val exerciseRepository: ExerciseRepository,
    private val clock: Clock,
) : PlanRepository {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun today(): LocalDate = LocalDate.now(clock)

    private fun WorkoutScheduleEntity.toModel(): ScheduledSession? = runCatching {
        ScheduledSession(
            id = id,
            planId = planId,
            date = LocalDate.ofEpochDay(epochDay),
            prescription = json.decodeFromString(SessionPrescription.serializer(), contentJson),
            status = runCatching { ScheduleStatus.valueOf(status) }.getOrDefault(ScheduleStatus.PLANNED),
            movedFrom = movedFromEpochDay?.let(LocalDate::ofEpochDay),
        )
    }.getOrNull()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val activePlan: Flow<ActivePlan?> = dao.observeActivePlan().flatMapLatest { plan ->
        if (plan == null) flowOf(null)
        else dao.observeSchedules(plan.id).map { rows ->
            ActivePlan(
                id = plan.id,
                name = plan.name,
                startDate = LocalDate.ofEpochDay(plan.startEpochDay),
                weeks = plan.durationWeeks,
                createdAtEpochMs = plan.createdAtEpochMs,
                parameters = runCatching { json.decodeFromString(PlanParameters.serializer(), plan.parametersJson) }.getOrNull(),
                sessions = rows.mapNotNull { it.toModel() },
            )
        }
    }

    override fun session(id: Long): Flow<ScheduledSession?> = dao.observeSchedule(id).map { it?.toModel() }

    override suspend fun generatePlan(startDate: LocalDate?): GenerationResult {
        val profile = profileRepository.profile.first() ?: return GenerationResult.NoProfile
        return generatePlanFor(profile, startDate)
    }

    override suspend fun generatePlanFor(profile: UserProfile, startDate: LocalDate?): GenerationResult.Generated {
        val catalog = exerciseRepository.exercises.first()
        val start = startDate ?: today()
        val plan = PlanGenerator(catalog).generate(profile, start)
        val entity = WorkoutPlanEntity(
            name = plan.name,
            startEpochDay = plan.startDate.toEpochDay(),
            durationWeeks = plan.weeks,
            isActive = true,
            parametersJson = json.encodeToString(PlanParameters.serializer(), plan.parameters),
            createdAtEpochMs = clock.millis(),
        )
        val id = dao.replaceActivePlan(entity, { planId ->
            plan.sessions.map { s ->
                WorkoutScheduleEntity(
                    planId = planId,
                    epochDay = s.date.toEpochDay(),
                    title = s.prescription.title,
                    sessionType = s.prescription.focus.name,
                    plannedMinutes = s.prescription.plannedMinutes,
                    contentJson = json.encodeToString(SessionPrescription.serializer(), s.prescription),
                    status = ScheduleStatus.PLANNED.name,
                )
            }
        }, today().toEpochDay())
        return GenerationResult.Generated(id, plan.sessions.size)
    }

    override suspend fun moveSession(id: Long, newDate: LocalDate): MoveResult {
        val row = dao.getSchedule(id) ?: return MoveResult.NOT_FOUND
        if (row.status == ScheduleStatus.DONE.name) return MoveResult.NOT_MOVABLE
        if (newDate.isBefore(today())) return MoveResult.IN_THE_PAST
        if (dao.countOnDay(row.planId, newDate.toEpochDay(), row.id) > 0) return MoveResult.DAY_TAKEN
        if (newDate.toEpochDay() == row.epochDay) return MoveResult.MOVED
        dao.updateSchedule(
            row.copy(
                epochDay = newDate.toEpochDay(),
                movedFromEpochDay = row.movedFromEpochDay ?: row.epochDay,
                status = ScheduleStatus.PLANNED.name,
            ),
        )
        return MoveResult.MOVED
    }

    override suspend fun setStatus(id: Long, status: ScheduleStatus) {
        val row = dao.getSchedule(id) ?: return
        dao.updateSchedule(row.copy(status = status.name))
    }

    private suspend fun adapt(id: Long, transform: (SessionAdapter, SessionPrescription) -> SessionPrescription?): Boolean {
        val row = dao.getSchedule(id) ?: return false
        val current = row.toModel()?.prescription ?: return false
        val profile = profileRepository.profile.first() ?: return false
        val adapter = SessionAdapter(exerciseRepository.exercises.first(), profile)
        val adapted = transform(adapter, current)
        if (adapted == null) {
            dao.updateSchedule(row.copy(status = ScheduleStatus.SKIPPED.name))
            return false
        }
        dao.updateSchedule(
            row.copy(
                title = adapted.title,
                sessionType = adapted.focus.name,
                plannedMinutes = adapted.plannedMinutes,
                contentJson = json.encodeToString(SessionPrescription.serializer(), adapted),
            ),
        )
        return true
    }

    override suspend fun adaptDuration(id: Long, minutes: Int) {
        adapt(id) { adapter, s -> adapter.adaptDuration(s, minutes, seed = (id % 3).toInt()) }
    }

    override suspend fun adaptForReadiness(id: Long, readiness: Readiness): Boolean =
        adapt(id) { adapter, s -> adapter.adaptForReadiness(s, readiness) }

    override suspend fun replaceExercise(id: Long, exerciseId: String, replacementId: String): Boolean {
        val row = dao.getSchedule(id) ?: return false
        if (row.status == ScheduleStatus.DONE.name) return false
        val current = row.toModel()?.prescription ?: return false
        val replacement = exerciseRepository.exercise(replacementId).first() ?: return false
        val index = current.exercises.indexOfFirst { it.exerciseId == exerciseId }
        if (index < 0 || current.exercises.any { it.exerciseId == replacementId }) return false
        // Sécurité : le remplaçant doit être compatible avec le matériel et les limitations de l'utilisateur.
        val profile = profileRepository.profile.first() ?: return false
        if (!replacement.isDoableWith(profile.equipment) || replacement.conflictsWith(profile.limitations).isNotEmpty()) return false
        val old = current.exercises[index]
        val timed = replacement.durationMinSec != null
        val updated = old.copy(
            exerciseId = replacement.id,
            nameFr = replacement.nameFr,
            perSide = replacement.perSide,
            repsMin = if (timed) null else old.repsMin ?: replacement.repsMin,
            repsMax = if (timed) null else old.repsMax ?: replacement.repsMax,
            durationSec = if (timed) old.durationSec ?: replacement.durationMinSec else null,
            note = "Remplace : ${old.nameFr}",
        )
        val prescription = current.copy(exercises = current.exercises.toMutableList().also { it[index] = updated })
        dao.updateSchedule(row.copy(contentJson = json.encodeToString(SessionPrescription.serializer(), prescription)))
        return true
    }
}

/** Le profil a-t-il changé depuis la génération du programme (programme à régénérer) ? */
fun Flow<ActivePlan?>.withProfileChange(profile: Flow<com.fitcoach.ai.core.model.UserProfile?>): Flow<Pair<ActivePlan?, Boolean>> =
    combine(this, profile) { plan, p -> plan to (plan != null && p != null && p.updatedAtEpochMs > plan.createdAtEpochMs) }

val SessionFocus.isStrength: Boolean
    get() = this == SessionFocus.FULL_BODY || this == SessionFocus.UPPER_BODY || this == SessionFocus.LOWER_BODY
