package com.fitcoach.ai.core.data.export

import com.fitcoach.ai.core.data.security.SensitiveDataCipher
import com.fitcoach.ai.core.database.dao.ExportDao
import com.fitcoach.ai.core.database.dao.ProfileDao
import com.fitcoach.ai.core.datastore.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import javax.inject.Inject

/**
 * Exporte toutes les données personnelles dans un JSON lisible (droit à la portabilité).
 * Les champs chiffrés sont exportés déchiffrés : le fichier appartient à l'utilisateur.
 * Le catalogue d'exercices n'est pas exporté (seuls les exercices personnels le sont).
 */
class DataExporter @Inject constructor(
    private val profileDao: ProfileDao,
    private val exportDao: ExportDao,
    private val settingsRepository: SettingsRepository,
    private val cipher: SensitiveDataCipher,
) {
    private val json = Json { prettyPrint = true; encodeDefaults = true }

    suspend fun exportJson(nowEpochMs: Long = System.currentTimeMillis(), appVersion: String = ""): String =
        withContext(Dispatchers.IO) {
            val profile = profileDao.getProfile()
            val settings = settingsRepository.settings.first()
            val root = buildJsonObject {
                put("format", "fitcoach-ai-export")
                put("formatVersion", FORMAT_VERSION)
                put("exportedAt", Instant.ofEpochMilli(nowEpochMs).toString())
                put("appVersion", appVersion)
                put(
                    "profile",
                    profile?.let { row ->
                        val p = json.encodeToJsonElement(row.profile).jsonObject
                        val limitations = row.profile.limitationsCipherText?.let { cipher.decrypt(it) }
                        JsonObject(p - "limitationsCipherText" + ("limitations" to JsonPrimitive(limitations)))
                    } ?: JsonNull,
                )
                put("goals", json.encodeToJsonElement(profile?.goals.orEmpty().sortedBy { it.priority }))
                put(
                    "appSettings",
                    buildJsonObject {
                        put("themeMode", settings.themeMode.name)
                        put("dynamicColor", settings.dynamicColor)
                        put("keepScreenOnDuringWorkout", settings.keepScreenOnDuringWorkout)
                    },
                )
                put("preferences", json.encodeToJsonElement(exportDao.preferences()))
                put("customExercises", json.encodeToJsonElement(exportDao.customExercises()))
                put("workoutPlans", json.encodeToJsonElement(exportDao.plans()))
                put("workoutSchedule", json.encodeToJsonElement(exportDao.schedules()))
                put("workoutSessions", json.encodeToJsonElement(exportDao.sessions()))
                put("exerciseSets", json.encodeToJsonElement(exportDao.sets()))
                put("personalRecords", json.encodeToJsonElement(exportDao.records()))
                put(
                    "recoveryLogs",
                    JsonArray(
                        exportDao.recoveryLogs().map { log ->
                            val o = json.encodeToJsonElement(log).jsonObject
                            val notes = log.notesCipherText?.let { cipher.decrypt(it) }
                            val symptoms = log.symptomsCipherText?.let { cipher.decrypt(it) }
                            JsonObject(o - "notesCipherText" - "symptomsCipherText" +
                                ("notes" to JsonPrimitive(notes)) + ("symptoms" to JsonPrimitive(symptoms)))
                        },
                    ),
                )
                put("bodyMeasurements", json.encodeToJsonElement(exportDao.measurements()))
                put("hydrationLogs", json.encodeToJsonElement(exportDao.hydrationLogs()))
            }
            json.encodeToString(JsonElement.serializer(), root)
        }

    companion object {
        const val FORMAT_VERSION = 1
    }
}
