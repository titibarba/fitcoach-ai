package com.fitcoach.ai.program

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.TestProfiles
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.core.engine.SessionBlock
import com.fitcoach.ai.core.engine.SessionFocus
import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.PhysicalLimitations
import com.fitcoach.ai.core.model.UserProfile
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ProgramFlowTest : AppTestBase() {

    // Haltères, lundi/mercredi/vendredi, genou signalé.
    override val seedProfile: UserProfile = TestProfiles.sample.copy(limitations = PhysicalLimitations(setOf(BodyArea.KNEE)))

    private fun plan() = runBlocking { planRepository.activePlan.first() }!!

    private fun openNextSession() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROGRAM}")
        waitForTag("program_next_session", 10_000)
        lazyClick(Routes.PROGRAM, "program_next_session")
        waitForScreen("session_detail")
        waitForTag("session_date")
    }

    @Test
    fun programme_genere_coherent_avec_le_profil() {
        val p = plan()
        val n = seedProfile.sessionsPerWeek
        // Selon le jour d'exécution, des séances de la 1re semaine peuvent déjà être passées : elles ne sont pas planifiées.
        assertTrue(p.sessions.size in (3 * n)..(4 * n))
        assertTrue(p.sessions.none { it.date.isBefore(java.time.LocalDate.now()) })
        p.sessions.forEach { s ->
            assertTrue(s.date.dayOfWeek in seedProfile.availableDays)
            assertTrue(s.prescription.estimatedMinutes <= seedProfile.sessionDuration.minutes + 1)
        }
        waitForScreen(Routes.HOME)
        waitForTag("home_next_session", 10_000)
    }

    @Test
    fun detail_de_seance_et_ouverture_d_un_exercice() {
        openNextSession()
        val first = plan().nextSession(java.time.LocalDate.now())!!.prescription.block(SessionBlock.MAIN).first()
        lazyClick("session_detail", "prescribed_${first.exerciseId}")
        waitForScreen("exercise_detail")
        waitForTag("muscle_map", 10_000)
    }

    @Test
    fun je_n_ai_que_20_minutes() {
        openNextSession()
        lazyClick("session_detail", "action_duration")
        click("duration_20")
        waitForTag("session_message")
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithTag("session_minutes").assertTextContains("20 min", substring = true) }.isSuccess
        }
        assertTrue(plan().nextSession(java.time.LocalDate.now())!!.prescription.estimatedMinutes <= 21)
    }

    @Test
    fun fatigue_importante_recuperation_active() {
        openNextSession()
        lazyClick("session_detail", "action_fatigue")
        click("fatigue_poor")
        waitForTag("session_message")
        eventually {
            plan().nextSession(java.time.LocalDate.now())?.prescription?.focus == SessionFocus.MOBILITY
        }
    }

    @Test
    fun symptome_inhabituel_pas_d_entrainement_et_conseil() {
        openNextSession()
        val id = plan().nextSession(java.time.LocalDate.now())!!.id
        lazyClick("session_detail", "action_fatigue")
        click("fatigue_symptom")
        waitForTag("session_message")
        compose.onNodeWithText("professionnel de la santé", substring = true).assertExists()
        eventually { plan().sessions.first { it.id == id }.status == ScheduleStatus.SKIPPED }
    }

    @Test
    fun deplacer_une_seance_vers_un_jour_libre() {
        openNextSession()
        val p = plan()
        val s = p.nextSession(java.time.LocalDate.now())!!
        val free = (0L until 14L).map { java.time.LocalDate.now().plusDays(it) }.first { d -> p.sessions.none { it.date == d } }
        lazyClick("session_detail", "action_move")
        compose.onNodeWithTag("move_day_${free.toEpochDay()}").performScrollToAndClick()
        waitForTag("session_message")
        eventually { plan().sessions.first { it.id == s.id }.date == free }
        assertEquals(s.date, plan().sessions.first { it.id == s.id }.movedFrom)
    }

    @Test
    fun calendrier_affiche_les_seances_et_navigue_entre_les_semaines() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROGRAM}")
        waitForTag("program_next_session", 10_000)
        lazyClick(Routes.PROGRAM, "program_open_calendar")
        waitForScreen(Routes.CALENDAR)
        val s = plan().sessions.first()
        compose.onNodeWithTag("list_${Routes.CALENDAR}").performScrollToNodeSafe("calendar_session_${s.id}")
        click("calendar_next")
        val nextWeekSession = plan().sessions.first { it.date >= s.date.plusDays(7 - s.date.dayOfWeek.value.toLong() + 1) }
        compose.onNodeWithTag("list_${Routes.CALENDAR}").performScrollToNodeSafe("calendar_session_${nextWeekSession.id}")
    }

    private fun SemanticsNodeInteraction.performScrollToNodeSafe(tag: String) {
        compose.waitUntil(5_000) { runCatching { performScrollToNode(hasTestTag(tag)) }.isSuccess }
    }

    private fun SemanticsNodeInteraction.performScrollToAndClick() {
        performSemanticsAction(SemanticsActions.OnClick)
    }
}

/** Sans programme (profil créé avant la phase 4) : génération depuis l'écran Programme. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ProgramGenerationTest : AppTestBase() {
    override val seedPlan = false

    @Test
    fun generer_depuis_l_ecran_programme() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROGRAM}")
        waitForTag("program_generate", 10_000)
        click("program_generate")
        waitForTag("program_next_session", 10_000)
        assertTrue(runBlocking { planRepository.activePlan.first() } != null)
    }
}
