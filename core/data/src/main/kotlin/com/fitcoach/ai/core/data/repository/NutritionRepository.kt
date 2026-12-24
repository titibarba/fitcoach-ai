package com.fitcoach.ai.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import com.fitcoach.ai.core.database.dao.TrainingDao
import com.fitcoach.ai.core.database.entity.BodyMeasurementEntity
import com.fitcoach.ai.core.database.entity.HydrationLogEntity
import com.fitcoach.ai.core.engine.NutritionScreening
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class NutritionSettings(
    /** Module activé par l'utilisateur (désactivé par défaut). */
    val enabled: Boolean = false,
    val screening: NutritionScreening = NutritionScreening(),
)

data class DailyWater(val date: LocalDate, val ml: Int)
data class WeightEntry(val date: LocalDate, val kg: Double)

@Singleton
class NutritionRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SensitiveDataCipher,
    private val dao: TrainingDao,
    private val profileRepository: ProfileRepository,
    private val clock: Clock,
) {
    private val mutex = Mutex()
    fun today(): LocalDate = LocalDate.now(clock)

    val settings: Flow<NutritionSettings> = dataStore.data.map { p ->
        // Réponses au questionnaire (santé) : chiffrées.
        val flags = p[SCREENING]?.let { cipher.decrypt(it) }.orEmpty().split(',').toSet()
        NutritionSettings(
            enabled = p[ENABLED] ?: false,
            screening = NutritionScreening(
                pregnantOrBreastfeeding = "pregnant" in flags,
                eatingDisorder = "eating_disorder" in flags,
                medicalCondition = "medical" in flags,
            ),
        )
    }

    suspend fun enable(screening: NutritionScreening) {
        val flags = buildList {
            if (screening.pregnantOrBreastfeeding) add("pregnant")
            if (screening.eatingDisorder) add("eating_disorder")
            if (screening.medicalCondition) add("medical")
        }.joinToString(",")
        dataStore.edit {
            it[ENABLED] = true
            it[SCREENING] = cipher.encrypt(flags)
        }
    }

    /** Désactivation : les réponses au questionnaire sont effacées ; le journal reste jusqu'à sa suppression. */
    suspend fun disable() {
        dataStore.edit {
            it[ENABLED] = false
            it.remove(SCREENING)
        }
    }

    /** Supprime l'hydratation et les pesées enregistrées. */
    suspend fun deleteLogs() = mutex.withLock {
        dao.deleteAllHydration()
        dao.deleteAllMeasurements()
    }

    /** 14 derniers jours (aujourd'hui compris), jours sans saisie à 0. */
    val water: Flow<List<DailyWater>> = flow {
        val today = today()
        val from = today.minusDays(13)
        emitAll(dao.observeHydration(from.toEpochDay()).map { rows ->
            val byDay = rows.associate { it.epochDay to it.waterMl }
            (0L..13L).map { from.plusDays(it) }.map { DailyWater(it, byDay[it.toEpochDay()] ?: 0) }
        })
    }

    suspend fun addWater(deltaMl: Int) = mutex.withLock {
        val day = today().toEpochDay()
        val existing = dao.hydration(day)
        val ml = ((existing?.waterMl ?: 0) + deltaMl).coerceIn(0, 10_000)
        dao.upsertHydration(HydrationLogEntity(id = existing?.id ?: 0, epochDay = day, waterMl = ml))
    }

    /** Pesées des 180 derniers jours (une valeur par jour : la dernière saisie). */
    val weights: Flow<List<WeightEntry>> = flow {
        emitAll(dao.observeWeights(today().minusDays(180).toEpochDay()).map { rows ->
            rows.groupBy { it.epochDay }.map { (d, v) -> WeightEntry(LocalDate.ofEpochDay(d), v.last().weightKg!!) }.sortedBy { it.date }
        })
    }

    /**
     * Enregistre le poids du jour et met à jour le profil (les estimations et le programme utilisent le poids actuel).
     * Retourne false si la valeur est hors limites.
     */
    suspend fun logWeight(kg: Double): Boolean = mutex.withLock {
        if (kg !in 30.0..300.0) return@withLock false
        val day = today().toEpochDay()
        dao.deleteMeasurementsOn(day, SOURCE_MANUAL)
        dao.insertMeasurement(BodyMeasurementEntity(epochDay = day, weightKg = kg, bodyFatPercent = null, waistCm = null, source = SOURCE_MANUAL))
        profileRepository.profile.first()?.let { profileRepository.saveProfile(it.copy(weightKg = kg, updatedAtEpochMs = clock.millis())) }
        true
    }

    private companion object {
        const val SOURCE_MANUAL = "MANUAL"
        val ENABLED = booleanPreferencesKey("nutrition_enabled")
        val SCREENING = stringPreferencesKey("nutrition_screening_cipher")
    }
}
