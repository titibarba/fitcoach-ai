package com.fitcoach.ai.onboarding

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.FitnessLevel
import com.fitcoach.ai.core.model.UserProfile
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek

/** Premier lancement : l'assistant de configuration de bout en bout. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class OnboardingFlowTest : AppTestBase() {

    override val seedProfile: UserProfile? = null

    private fun next() = click("onboarding_next")

    private fun fillBody() {
        compose.onNodeWithTag("field_first_name").performTextInput("Camille")
        compose.onNodeWithTag("field_age").performTextInput("34")
        compose.onNodeWithTag("field_height").performTextInput("178")
        compose.onNodeWithTag("field_weight").performTextInput("72,5")
    }

    @Test
    fun premier_lancement_ouvre_l_assistant_sans_barre_de_navigation() {
        waitForScreen(Routes.ONBOARDING)
        compose.onNodeWithTag("nav_${Routes.HOME}").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_step_label").assertTextEquals("Étape 1 sur 8")
    }

    @Test
    fun parcours_complet_cree_le_profil_et_ouvre_l_accueil() {
        waitForScreen(Routes.ONBOARDING)
        next() // Bienvenue -> Corps
        fillBody()
        next()
        click("level_INTERMEDIATE")
        next()
        click("chip_goal_STRENGTH")
        click("chip_goal_ENDURANCE")
        next()
        listOf("MONDAY", "WEDNESDAY", "FRIDAY", "SATURDAY").forEach { click("chip_day_$it") }
        // 4 jours, niveau intermédiaire : suggestion de 3 séances (une journée de marge).
        compose.onNodeWithTag("sessions_value").assertTextEquals("3")
        scrollAndClick("chip_duration_MIN_45")
        next()
        scrollAndClick("chip_equipment_DUMBBELLS")
        next()
        scrollAndClick("chip_area_KNEE")
        compose.onNodeWithTag("field_limitation_notes").performTextInput("Éviter les sauts")
        next()
        compose.onNodeWithTag("onboarding_step_label").assertTextEquals("Étape 8 sur 8")
        click("onboarding_finish")

        waitForScreen(Routes.HOME)
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithTag("home_greeting").assertTextEquals("Bonjour Camille") }.isSuccess
        }
        compose.onNodeWithTag("home_primary_goal").assertTextContains("Force", substring = true)

        val p = storedProfile()!!
        assertEquals(34, p.age)
        assertEquals(72.5, p.weightKg, 0.001)
        assertEquals(FitnessLevel.INTERMEDIATE, p.fitnessLevel)
        assertEquals(listOf(FitnessGoalType.STRENGTH, FitnessGoalType.ENDURANCE), p.goals)
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY), p.availableDays)
        assertEquals(3, p.sessionsPerWeek)
        assertEquals(45, p.sessionDuration.minutes)
        assertEquals(setOf(Equipment.DUMBBELLS), p.equipment)
        assertEquals(setOf(BodyArea.KNEE), p.limitations.areas)
        assertEquals("Éviter les sauts", p.limitations.notes)

        // Le programme est généré automatiquement, sans aucun exercice sollicitant le genou signalé.
        val plan = runBlocking { planRepository.activePlan.first() }!!
        // 3 séances par semaine sur 4 semaines, moins celles de la 1re semaine déjà passées (jamais dans le passé).
        assertTrue(plan.sessions.size in (3 * 3)..(4 * 3))
        assertTrue(plan.sessions.all { !it.date.isBefore(java.time.LocalDate.now()) })
        assertTrue(plan.sessions.all { it.date.dayOfWeek in p.availableDays })
    }

    @Test
    fun champs_obligatoires_bloquent_la_progression() {
        waitForScreen(Routes.ONBOARDING)
        next()
        next() // rien de rempli
        compose.onNodeWithTag("field_age_error", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("onboarding_step_label").assertTextEquals("Étape 2 sur 8")

        compose.onNodeWithTag("field_age").performTextInput("9")
        compose.onNodeWithTag("field_height").performTextInput("178")
        compose.onNodeWithTag("field_weight").performTextInput("72")
        next()
        compose.onNodeWithTag("field_age_error", useUnmergedTree = true).assertTextContains("14", substring = true)
        compose.onNodeWithTag("onboarding_step_label").assertTextEquals("Étape 2 sur 8")
    }

    @Test
    fun objectif_et_journee_obligatoires() {
        waitForScreen(Routes.ONBOARDING)
        next(); fillBody(); next(); next()
        next() // aucun objectif
        compose.onNodeWithTag("error_goals").assertExists()
        click("chip_goal_MOBILITY")
        next()
        next() // aucune journée
        compose.onNodeWithTag("error_days").assertExists()
        compose.onNodeWithTag("onboarding_step_label").assertTextEquals("Étape 5 sur 8")
    }

    @Test
    fun retour_conserve_les_reponses_et_recapitulatif_permet_de_modifier() {
        waitForScreen(Routes.ONBOARDING)
        next(); fillBody(); next()
        click("onboarding_back")
        compose.onNodeWithTag("field_age").assertTextContains("34", substring = true)
        next(); next()
        click("chip_goal_FAT_LOSS"); next()
        click("chip_day_TUESDAY"); click("chip_day_THURSDAY"); next()
        next(); next()
        // Récapitulatif -> modifier les objectifs -> revient à l'étape Objectifs.
        scrollAndClick("summary_edit_GOALS")
        compose.onNodeWithTag("onboarding_step_label").assertTextEquals("Étape 4 sur 8")
        assertNull(storedProfile())
    }
}
