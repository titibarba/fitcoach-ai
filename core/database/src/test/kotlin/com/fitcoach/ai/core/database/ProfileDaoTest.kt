package com.fitcoach.ai.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitcoach.ai.core.database.entity.FitnessGoalEntity
import com.fitcoach.ai.core.database.entity.UserProfileEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProfileDaoTest {

    private lateinit var db: FitCoachDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FitCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() = db.close()

    private fun entity(age: Int = 30) = UserProfileEntity(
        firstName = "Alex", age = age, heightCm = 178, weightKg = 72.5, sex = "UNSPECIFIED",
        fitnessLevel = "BEGINNER", experience = "NONE", activities = "RUNNING",
        availableDays = "MONDAY,FRIDAY", sessionsPerWeek = 2, sessionMinutes = 30,
        location = "HOME", equipment = "", preferredTypes = "", preferredTime = "FLEXIBLE",
        limitationsCipherText = null, createdAtEpochMs = 1, updatedAtEpochMs = 1,
    )

    private fun goals(vararg names: String) = names.mapIndexed { i, g ->
        FitnessGoalEntity(profileId = UserProfileEntity.SINGLE_USER_ID, goal = g, priority = i)
    }

    @Test
    fun aucun_profil_au_depart() = runTest {
        assertNull(db.profileDao().observeProfile().first())
    }

    @Test
    fun sauvegarde_et_lecture_avec_objectifs() = runTest {
        db.profileDao().saveProfileWithGoals(entity(), goals("STRENGTH", "ENDURANCE"))
        val loaded = db.profileDao().observeProfile().first()!!
        assertEquals(30, loaded.profile.age)
        assertEquals(listOf("STRENGTH", "ENDURANCE"), loaded.goals.sortedBy { it.priority }.map { it.goal })
    }

    @Test
    fun mise_a_jour_remplace_les_objectifs_sans_doublon() = runTest {
        val dao = db.profileDao()
        dao.saveProfileWithGoals(entity(), goals("STRENGTH", "ENDURANCE"))
        dao.saveProfileWithGoals(entity(age = 31), goals("MOBILITY"))
        val loaded = dao.getProfile()!!
        assertEquals(31, loaded.profile.age)
        assertEquals(listOf("MOBILITY"), loaded.goals.map { it.goal })
    }

    @Test
    fun suppression_en_cascade_des_objectifs() = runTest {
        val dao = db.profileDao()
        dao.saveProfileWithGoals(entity(), goals("STRENGTH"))
        dao.deleteAll()
        assertNull(dao.getProfile())
        val remaining = db.query("SELECT COUNT(*) FROM fitness_goal", null).use { it.moveToFirst(); it.getInt(0) }
        assertEquals(0, remaining)
    }
}
