package com.fitcoach.ai.profile

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.TestProfiles
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlinx.coroutines.flow.first
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Consultation, modification et suppression du profil. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ProfileManagementTest : AppTestBase() {
    @javax.inject.Inject lateinit var health: com.fitcoach.ai.core.data.health.HealthDataSource
    @javax.inject.Inject lateinit var nutrition: com.fitcoach.ai.core.data.repository.NutritionRepository


    private fun openProfile() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROFILE}")
        waitForScreen(Routes.PROFILE)
        waitForTag("profile_name")
    }

    @Test
    fun le_profil_affiche_les_informations_enregistrees() {
        openProfile()
        compose.onNodeWithTag("profile_name").assertTextEquals("Alex")
    }

    @Test
    fun modifier_les_objectifs() {
        openProfile()
        lazyClick(Routes.PROFILE, "edit_GOALS")
        waitForScreen("profile_edit")
        waitForTag("chip_goal_MOBILITY")
        lazyClick("profile_edit", "chip_goal_MOBILITY")
        lazyClick("profile_edit", "profile_edit_save")
        waitForScreen(Routes.PROFILE)
        assertEquals(
            listOf(FitnessGoalType.STRENGTH, FitnessGoalType.ENDURANCE, FitnessGoalType.MOBILITY),
            storedProfile()!!.goals,
        )
    }

    @Test
    fun modification_invalide_refusee() {
        openProfile()
        lazyClick(Routes.PROFILE, "edit_BODY")
        waitForScreen("profile_edit")
        waitForTag("field_age")
        compose.onNodeWithTag("field_age").performTextClearance()
        compose.onNodeWithTag("field_age").performTextInput("150")
        lazyClick("profile_edit", "profile_edit_save")
        waitForTag("field_age_error")
        compose.onNodeWithTag("screen_profile_edit").assertExists()
        assertEquals(TestProfiles.sample.age, storedProfile()!!.age)
    }

    @Test
    fun modifier_le_poids() {
        openProfile()
        lazyClick(Routes.PROFILE, "edit_BODY")
        waitForTag("field_weight")
        compose.onNodeWithTag("field_weight").performTextClearance()
        compose.onNodeWithTag("field_weight").performTextInput("70,2")
        lazyClick("profile_edit", "profile_edit_save")
        waitForScreen(Routes.PROFILE)
        assertEquals(70.2, storedProfile()!!.weightKg, 0.001)
        assertEquals(TestProfiles.sample.createdAtEpochMs, storedProfile()!!.createdAtEpochMs)
    }

    @Test
    fun annuler_la_suppression_conserve_les_donnees() {
        openProfile()
        lazyClick(Routes.PROFILE, "profile_link_${Routes.SETTINGS}")
        waitForScreen(Routes.SETTINGS)
        lazyClick(Routes.SETTINGS, "delete_all_data")
        click("cancel_delete")
        compose.onNodeWithTag("screen_${Routes.SETTINGS}").assertExists()
        assertEquals("Alex", storedProfile()!!.firstName)
    }

    @Test
    fun supprimer_toutes_les_donnees_ramene_a_l_assistant() {
        val fake = health as com.fitcoach.ai.di.FakeHealthDataSource
        fake.granted = fake.permissions
        kotlinx.coroutines.runBlocking {
            nutrition.enable(com.fitcoach.ai.core.engine.NutritionScreening(eatingDisorder = true))
            nutrition.addWater(500)
        }
        openProfile()
        lazyClick(Routes.PROFILE, "profile_link_${Routes.SETTINGS}")
        waitForScreen(Routes.SETTINGS)
        lazyClick(Routes.SETTINGS, "delete_all_data")
        click("confirm_delete")
        waitForScreen(Routes.ONBOARDING)
        compose.onNodeWithTag("nav_${Routes.HOME}").assertDoesNotExist()
        assertNull(storedProfile())
        eventually { fake.revoked }
        kotlinx.coroutines.runBlocking {
            val settings = nutrition.settings.first()
            org.junit.Assert.assertFalse(settings.enabled || settings.screening.eatingDisorder)
            assertEquals(0, nutrition.water.first().last().ml)
        }
    }
}
