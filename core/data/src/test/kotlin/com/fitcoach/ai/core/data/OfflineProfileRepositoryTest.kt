package com.fitcoach.ai.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitcoach.ai.core.data.repository.OfflineProfileRepository
import com.fitcoach.ai.core.data.security.AesGcmCipher
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.ProfileDraft
import com.fitcoach.ai.core.model.SportActivity
import com.fitcoach.ai.core.model.TrainingType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
class OfflineProfileRepositoryTest {

    private lateinit var db: FitCoachDatabase
    private lateinit var repo: OfflineProfileRepository
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    private val profile = ProfileDraft(
        firstName = "Alex", ageText = "34", heightText = "178", weightText = "72,5",
        activities = setOf(SportActivity.RUNNING, SportActivity.CYCLING),
        goals = listOf(FitnessGoalType.ENDURANCE, FitnessGoalType.STRENGTH, FitnessGoalType.MOBILITY),
        availableDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY, DayOfWeek.SUNDAY),
        equipment = setOf(Equipment.DUMBBELLS, Equipment.PULL_UP_BAR),
        preferredTypes = setOf(TrainingType.CARDIO),
        limitedAreas = setOf(BodyArea.KNEE, BodyArea.LOWER_BACK),
        limitationNotes = "Ménisque fragile",
    ).toProfile(1_000L)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FitCoachDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = OfflineProfileRepository(db.profileDao(), AesGcmCipher({ key }))
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun profil_absent_au_depart() = runTest { assertNull(repo.profile.first()) }

    @Test
    fun sauvegarde_puis_relecture_identique() = runTest {
        repo.saveProfile(profile)
        assertEquals(profile, repo.profile.first())
    }

    @Test
    fun ordre_des_objectifs_conserve() = runTest {
        repo.saveProfile(profile)
        assertEquals(FitnessGoalType.ENDURANCE, repo.profile.first()!!.primaryGoal)
    }

    @Test
    fun limitations_chiffrees_dans_la_base() = runTest {
        repo.saveProfile(profile)
        val stored = db.profileDao().getProfile()!!.profile.limitationsCipherText!!
        assertFalse(stored.contains("Ménisque"))
        assertFalse(stored.contains("KNEE"))
    }

    @Test
    fun sans_limitation_rien_n_est_stocke() = runTest {
        repo.saveProfile(profile.copy(limitations = profile.limitations.copy(areas = emptySet(), notes = "")))
        assertNull(db.profileDao().getProfile()!!.profile.limitationsCipherText)
    }

    @Test
    fun cle_perdue_le_profil_reste_lisible_sans_limitations() = runTest {
        repo.saveProfile(profile)
        val otherKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val loaded = OfflineProfileRepository(db.profileDao(), AesGcmCipher({ otherKey })).profile.first()!!
        assertTrue(loaded.limitations.isEmpty)
        assertEquals(profile.age, loaded.age)
    }
}
