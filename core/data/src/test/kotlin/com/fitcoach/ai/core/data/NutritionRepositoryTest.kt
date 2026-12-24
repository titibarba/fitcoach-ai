package com.fitcoach.ai.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitcoach.ai.core.data.repository.NutritionRepository
import com.fitcoach.ai.core.data.repository.OfflineProfileRepository
import com.fitcoach.ai.core.data.security.AesGcmCipher
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.engine.NutritionScreening
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.ProfileDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
class NutritionRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val today = LocalDate.of(2026, 12, 24)
    private val clock = TestClock(today.atTime(9, 0).toInstant(ZoneOffset.UTC))
    private lateinit var db: FitCoachDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var profiles: OfflineProfileRepository
    private lateinit var repo: NutritionRepository
    private lateinit var store: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FitCoachDatabase::class.java)
            .allowMainThreadQueries().build()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val cipher = AesGcmCipher({ key })
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        store = PreferenceDataStoreFactory.create(scope = scope, produceFile = { java.io.File(tmp.root, "n.preferences_pb") })
        profiles = OfflineProfileRepository(db.profileDao(), cipher)
        profiles.saveProfile(ProfileDraft(ageText = "34", heightText = "178", weightText = "75", goals = listOf(FitnessGoalType.FAT_LOSS),
            availableDays = setOf(DayOfWeek.MONDAY)).toProfile(0L))
        repo = NutritionRepository(store, cipher, db.trainingDao(), profiles, clock)
    }

    @After
    fun tearDown() { db.close(); scope.cancel() }

    @Test
    fun activation_questionnaire_chiffre_puis_desactivation() = runBlocking {
        assertFalse(repo.settings.first().enabled)
        repo.enable(NutritionScreening(eatingDisorder = true))
        val s = repo.settings.first()
        assertTrue(s.enabled && s.screening.eatingDisorder && !s.screening.medicalCondition)
        val raw = store.data.first().asMap().values.joinToString()
        assertFalse(raw.contains("eating_disorder"))
        repo.disable()
        assertEquals(NutritionScreening(), repo.settings.first().screening)
        assertFalse(repo.settings.first().enabled)
    }

    @Test
    fun hydratation_cumulee_par_jour_et_jamais_negative() = runBlocking {
        repo.addWater(250); repo.addWater(250); repo.addWater(500)
        assertEquals(1000, repo.water.first().last().ml)
        assertEquals(14, repo.water.first().size)
        repo.addWater(-5000)
        assertEquals(0, repo.water.first().last().ml)
        clock.advance(86_400)
        repo.addWater(250)
        assertEquals(listOf(0, 250), repo.water.first().takeLast(2).map { it.ml })
    }

    @Test
    fun pesee_met_a_jour_le_profil_une_valeur_par_jour() = runBlocking {
        assertTrue(repo.logWeight(74.2))
        assertTrue(repo.logWeight(74.0)) // correction le même jour
        assertFalse(repo.logWeight(12.0))
        assertEquals(listOf(74.0), repo.weights.first().map { it.kg })
        assertEquals(74.0, profiles.profile.first()!!.weightKg, 0.0)
        repo.deleteLogs()
        assertTrue(repo.weights.first().isEmpty())
    }
}
