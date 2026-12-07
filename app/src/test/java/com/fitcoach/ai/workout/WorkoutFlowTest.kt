package com.fitcoach.ai.workout

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToIndex
import com.fitcoach.ai.ui.label
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.core.data.repository.WorkoutRepository
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import javax.inject.Inject

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class WorkoutFlowTest : AppTestBase() {

    @Inject
    lateinit var workoutRepository: WorkoutRepository

    private fun active() = runBlocking { workoutRepository.activeWorkout.first() }
    private fun plan() = runBlocking { planRepository.activePlan.first() }!!

    private fun startFromProgram() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROGRAM}")
        waitForTag("program_next_session", 10_000)
        lazyClick(Routes.PROGRAM, "program_next_session")
        waitForScreen("session_detail")
        waitForTag("action_start")
        click("action_start")
        waitForScreen(Routes.WORKOUT)
        waitForTag("workout_exercise_name", 10_000)
    }

    private fun validate() {
        lazyClick(Routes.WORKOUT, "workout_validate")
        compose.waitForIdle()
    }

    /** Valide une série et attend qu'elle soit enregistrée (évite de relire un état périmé). */
    private fun validateAndWait() {
        val n = active()!!.sets.size
        validate()
        eventually { active()!!.sets.size > n }
    }

    /**
     * Passe l'exercice courant et attend que la position change. Le clic peut être traité alors que
     * l'appel de test signale une erreur (bouton retiré pendant la recomposition) : on vérifie la base
     * avant toute nouvelle tentative pour ne jamais passer deux exercices.
     */
    private fun skipAndWait() {
        val pos = active()?.position ?: return
        eventually { active()?.position != pos || runCatching { lazyClick(Routes.WORKOUT, "workout_skip") }.isSuccess }
        eventually { active()?.position != pos }
    }

    private fun skipToFirstLoadedOrMain() {
        // L'échauffement est un exercice en durée : on le valide.
        validate()
        eventually { active()!!.position!!.exerciseIndex >= 1 }
    }

    /** Démarre une séance de musculation (plusieurs séries), quel que soit le jour d'exécution. */
    private fun startStrengthSession() {
        val strength = plan().sessions.first { s -> s.status == ScheduleStatus.PLANNED && s.prescription.exercises.any { it.sets > 1 } }
        runBlocking { workoutRepository.start(strength.id) }
        waitForScreen(Routes.HOME)
        waitForTag("home_resume_workout", 10_000)
        lazyClick(Routes.HOME, "home_resume_workout")
        waitForScreen(Routes.WORKOUT)
        waitForTag("workout_exercise_name", 10_000)
    }

    @Test
    fun demarrer_valider_et_repos() {
        startStrengthSession()
        compose.onNodeWithTag("workout_timer").assertExists()
        assertEquals(1, active()!!.position!!.setNumber)
        while (active()!!.current!!.sets < 2) validateAndWait()
        val idx = active()!!.position!!.exerciseIndex
        val before = active()!!.sets.size
        validate()
        eventually { active()!!.sets.size == before + 1 }
        compose.onNodeWithTag("list_${Routes.WORKOUT}").performScrollToIndex(0)
        waitForTag("rest_card")
        lazyClick(Routes.WORKOUT, "rest_extend")
        lazyClick(Routes.WORKOUT, "rest_skip")
        eventually { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("rest_card")).fetchSemanticsNodes().isEmpty() }
        assertEquals(idx, active()!!.position!!.exerciseIndex)
        assertEquals(2, active()!!.position!!.setNumber)
    }

    @Test
    fun pause_et_reprise() {
        startFromProgram()
        click("workout_pause")
        waitForTag("workout_paused")
        eventually { active()!!.paused }
        lazyClick(Routes.WORKOUT, "workout_resume")
        eventually { !active()!!.paused }
    }

    @Test
    fun reprise_apres_fermeture_accidentelle() {
        startFromProgram()
        skipToFirstLoadedOrMain()
        validate()
        eventually { active()!!.sets.size == 2 }
        val position = active()!!.position
        relaunchApp()
        waitForScreen(Routes.HOME, 10_000)
        waitForTag("home_resume_workout", 10_000)
        lazyClick(Routes.HOME, "home_resume_workout")
        waitForScreen(Routes.WORKOUT)
        waitForTag("workout_set_label", 10_000)
        assertEquals(position, active()!!.position)
        compose.onNodeWithTag("workout_set_label").assertTextContains("Série ${position!!.setNumber} sur", substring = true)
    }

    @Test
    fun seance_complete_resume_et_calendrier() {
        val scheduleId = plan().nextSession(LocalDate.now())!!.id
        startFromProgram()
        // Passer rapidement tous les exercices sauf un, valider celui-ci.
        validate()
        eventually { active()!!.position!!.exerciseIndex >= 1 }
        while (active()?.position != null) skipAndWait()
        waitForTag("workout_complete")
        lazyClick(Routes.WORKOUT, "workout_finish_complete")
        waitForTag("finish_panel")
        lazyClick(Routes.WORKOUT, "finish_rpe_6")
        lazyClick(Routes.WORKOUT, "finish_confirm")
        waitForTag("workout_summary", 10_000)
        compose.onNodeWithTag("summary_sets").assertTextContains("Séries réalisées : 1", substring = true)
        assertNull(active())
        eventually { plan().sessions.first { it.id == scheduleId }.status == ScheduleStatus.DONE }
        lazyClick(Routes.WORKOUT, "summary_home")
        waitForScreen(Routes.HOME)
    }

    @Test
    fun douleur_arrete_l_exercice_et_le_signale() {
        startFromProgram()
        skipToFirstLoadedOrMain()
        val idx = active()!!.position!!.exerciseIndex
        lazyClick(Routes.WORKOUT, "workout_pain")
        click("pain_skip")
        eventually { active()!!.position!!.exerciseIndex > idx }
        assertTrue(active()!!.sets.filter { it.exerciseOrder == idx }.all { it.skipped && it.painReported })
    }

    @Test
    fun remplacer_un_exercice() {
        startFromProgram()
        skipToFirstLoadedOrMain()
        val before = active()!!.current!!.exerciseId
        lazyClick(Routes.WORKOUT, "workout_replace")
        compose.waitForIdle()
        compose.onAllNodes(tagStartsWith("replace_"))[0].performSemanticsAction(SemanticsActions.OnClick)
        eventually { active()!!.current!!.exerciseId != before }
        eventually {
            runCatching { compose.onNodeWithTag("workout_exercise_name").assertTextEquals(active()!!.current!!.nameFr) }.isSuccess
        }
    }

    @Test
    fun ecran_seance_sans_seance_en_cours_propose_de_demarrer() {
        waitForScreen(Routes.HOME)
        lazyClick(Routes.HOME, "quick_${Routes.WORKOUT}")
        waitForScreen(Routes.WORKOUT)
        waitForTag("workout_start", 10_000)
        click("workout_start")
        eventually { active() != null }
        waitForTag("workout_exercise_name", 10_000)
    }

    @Inject
    lateinit var exerciseRepository: com.fitcoach.ai.core.data.repository.ExerciseRepository

    @Test
    fun l_illustration_correspond_toujours_a_l_exercice_affiche() {
        startFromProgram()
        var checked = 0
        while (active()?.position != null && checked < 12) {
            val current = active()!!.current!!
            val primary = runBlocking(kotlinx.coroutines.Dispatchers.IO) { exerciseRepository.exercise(current.exerciseId).first() }!!.primaryMuscle
            compose.onNodeWithTag("list_${Routes.WORKOUT}").performScrollToIndex(0)
            eventually {
                runCatching {
                    compose.onNodeWithTag("workout_exercise_name").assertTextEquals(current.nameFr)
                    val desc = compose.onNodeWithTag("muscle_map").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()
                    check(desc.contains("${primary.label} (principal)")) { desc }
                }.isSuccess
            }
            lazyClick(Routes.WORKOUT, "workout_skip")
            eventually { active()?.position != null && active()!!.current != current || active()?.position == null }
            checked++
        }
        assertTrue(checked >= 3)
    }

    @Test
    fun abandonner() {
        startFromProgram()
        lazyClick(Routes.WORKOUT, "workout_finish")
        waitForTag("finish_panel")
        lazyClick(Routes.WORKOUT, "finish_abandon")
        eventually { active() == null }
    }
}

private fun tagStartsWith(prefix: String) = SemanticsMatcher("TestTag commence par $prefix") {
    it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
}
