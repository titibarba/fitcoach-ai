package com.fitcoach.ai.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitcoach.ai.core.data.export.DataExporter
import com.fitcoach.ai.core.data.repository.OfflineProfileRepository
import com.fitcoach.ai.core.data.security.AesGcmCipher
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.database.entity.RecoveryLogEntity
import com.fitcoach.ai.core.datastore.SettingsRepository
import com.fitcoach.ai.core.model.AppSettings
import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.ProfileDraft
import com.fitcoach.ai.core.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
class DataExporterTest {

    private lateinit var db: FitCoachDatabase
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val cipher = AesGcmCipher({ key })

    private val settings = object : SettingsRepository {
        override val settings = MutableStateFlow(AppSettings(themeMode = ThemeMode.DARK))
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setDynamicColor(enabled: Boolean) = Unit
        override suspend fun setKeepScreenOnDuringWorkout(enabled: Boolean) = Unit
        override suspend fun setOnboardingCompleted(completed: Boolean) = Unit
        override suspend fun resetAll() = Unit
    }

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FitCoachDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    private fun exporter() = DataExporter(db.profileDao(), db.exportDao(), settings, cipher)

    @Test
    fun export_sans_profil_reste_valide() = runTest {
        val root = Json.parseToJsonElement(exporter().exportJson(0L)).jsonObject
        assertEquals("fitcoach-ai-export", root["format"]!!.jsonPrimitive.content)
        assertEquals("null", root["profile"].toString())
    }

    @Test
    fun export_complet_dechiffre_et_lisible() = runTest {
        val profile = ProfileDraft(
            firstName = "Alex", ageText = "34", heightText = "178", weightText = "72,5",
            goals = listOf(FitnessGoalType.ENDURANCE, FitnessGoalType.STRENGTH),
            availableDays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
            limitedAreas = setOf(BodyArea.KNEE), limitationNotes = "Ménisque",
        ).toProfile(1L)
        OfflineProfileRepository(db.profileDao(), cipher).saveProfile(profile)
        db.trainingDao().upsertRecoveryLog(
            RecoveryLogEntity(epochDay = 5, sleepQuality = 4, fatigue = 2, soreness = 1, energy = 4, motivation = 5,
                restingHeartRate = 58, sleepMinutes = 450, notesCipherText = cipher.encrypt("Bien dormi"), source = "MANUAL",
                symptomsCipherText = cipher.encrypt("PALPITATIONS")),
        )

        val text = exporter().exportJson(0L, appVersion = "0.3.0")
        val root = Json.parseToJsonElement(text).jsonObject

        val p = root["profile"]!!.jsonObject
        assertEquals("Alex", p["firstName"]!!.jsonPrimitive.content)
        assertTrue(p["limitations"]!!.jsonPrimitive.content.contains("Ménisque"))
        assertFalse(p.containsKey("limitationsCipherText"))
        assertEquals(listOf("ENDURANCE", "STRENGTH"), root["goals"]!!.jsonArray.map { it.jsonObject["goal"]!!.jsonPrimitive.content })
        val log = root["recoveryLogs"]!!.jsonArray.single().jsonObject
        assertEquals("Bien dormi", log["notes"]!!.jsonPrimitive.content)
        assertEquals(58, log["restingHeartRate"]!!.jsonPrimitive.int)
        assertEquals("PALPITATIONS", log["symptoms"]!!.jsonPrimitive.content)
        assertEquals("DARK", root["appSettings"]!!.jsonObject["themeMode"]!!.jsonPrimitive.content)
        assertEquals(0, root["customExercises"]!!.jsonArray.size)
        // Aucune donnée chiffrée ne doit sortir telle quelle.
        assertFalse(text.contains("Cipher"))
    }
}
