package com.fitcoach.ai.navigation

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.core.model.UserProfile
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlinx.coroutines.flow.first

/**
 * Rendu réel des écrans (moteur graphique natif de Robolectric),
 * enregistré dans app/build/screenshots/ pour la revue visuelle.
 */
abstract class ScreenCaptureBase(private val suffix: String) : AppTestBase() {

    protected fun capture(name: String) {
        compose.waitForIdle()
        val dir = File("build/screenshots").apply { mkdirs() }
        onActivity { activity ->
            val view = activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(dir, "${name}_$suffix.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    protected fun open(route: String) {
        waitForTag("nav_$route")
        click("nav_$route")
        waitForScreen(route)
    }
}

abstract class MainScreensCaptureBase(suffix: String) : ScreenCaptureBase(suffix) {
    @javax.inject.Inject
    lateinit var workoutRepository: com.fitcoach.ai.core.data.repository.WorkoutRepository

    @Test
    fun capture_ecrans() {
        open(Routes.HOME); capture("01_accueil")
        open(Routes.PROGRAM)
        waitForTag("program_next_session", 15_000)
        capture("02_programme")
        lazyClick(Routes.PROGRAM, "program_next_session")
        waitForScreen("session_detail", 15_000)
        waitForTag("session_date", 15_000)
        capture("09_seance")
        click("nav_back")
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("screen_session_detail")).fetchSemanticsNodes().isEmpty() }
        lazyClick(Routes.PROGRAM, "program_open_calendar")
        waitForScreen(Routes.CALENDAR, 15_000)
        waitForTag("calendar_week_label", 15_000)
        eventually(15_000) { compose.onAllNodes(hasTestTag("calendar_today")).fetchSemanticsNodes().isNotEmpty() &&
            compose.onAllNodes(androidx.compose.ui.test.hasText("Repos", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        capture("10_calendrier")
        click("nav_back")
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("screen_calendar")).fetchSemanticsNodes().isEmpty() }
        open(Routes.COACH); capture("03_coach")
        open(Routes.PROFILE); capture("04_profil")
        lazyClick(Routes.PROFILE, "profile_link_${Routes.SETTINGS}")
        waitForScreen(Routes.SETTINGS)
        capture("05_parametres")
        click("nav_back")
        open(Routes.LIBRARY)
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithTag("library_count").assertTextContains("sur 153", substring = true) }.isSuccess
        }
        capture("06_bibliotheque")
        openExercise("bulgarian_split_squat"); capture("07_fiche_musculation")
    }

    @Test
    fun capture_entrainement() {
        // Séance de musculation, quel que soit le jour où le test s'exécute.
        val strength = kotlinx.coroutines.runBlocking { planRepository.activePlan.first() }!!.sessions
            .first { it.status == com.fitcoach.ai.core.data.repository.ScheduleStatus.PLANNED && it.prescription.exercises.any { e -> e.sets > 1 } }
        kotlinx.coroutines.runBlocking { workoutRepository.start(strength.id) }
        waitForScreen(Routes.HOME)
        waitForTag("home_resume_workout", 15_000)
        lazyClick(Routes.HOME, "home_resume_workout")
        waitForTag("workout_exercise_name", 15_000)
        // Avancer jusqu'au premier exercice à plusieurs séries, puis valider une série : repos affiché.
        val active = { kotlinx.coroutines.runBlocking { workoutRepository.activeWorkout.first() }!! }
        while (active().current!!.sets < 2) {
            val n = active().sets.size
            lazyClick(Routes.WORKOUT, "workout_validate")
            eventually(15_000) { active().sets.size > n }
        }
        lazyClick(Routes.WORKOUT, "workout_validate")
        eventually(15_000) { kotlinx.coroutines.runBlocking { workoutRepository.activeWorkout.first() }!!.restEndsAtEpochMs != null }
        compose.onNodeWithTag("list_${Routes.WORKOUT}").performScrollToIndex(0)
        waitForTag("rest_card", 15_000)
        compose.waitForIdle(); compose.waitForIdle()
        capture("11_entrainement_repos")
        lazyClick(Routes.WORKOUT, "rest_skip")
        compose.onNodeWithTag("list_${Routes.WORKOUT}").performScrollToIndex(0)
        eventually(15_000) { compose.onAllNodes(hasTestTag("rest_card")).fetchSemanticsNodes().isEmpty() }
        compose.waitForIdle(); compose.waitForIdle()
        capture("12_entrainement_serie")
    }

    @Test
    fun capture_fiche_cardio() {
        open(Routes.LIBRARY)
        compose.waitUntil(10_000) {
            runCatching { compose.onNodeWithTag("library_count").assertTextContains("sur 153", substring = true) }.isSuccess
        }
        openExercise("easy_run"); capture("08_fiche_cardio")
    }

    private fun openExercise(id: String) {
        lazyClick(Routes.LIBRARY, "exercise_$id")
        // Le rendu natif des captures est plus lent : attente plus longue.
        waitForScreen("exercise_detail", 15_000)
        waitForTag("muscle_map", 15_000)
    }
}

/** Captures de l'assistant de configuration (premier lancement, sans profil). */
abstract class OnboardingCaptureBase(suffix: String) : ScreenCaptureBase(suffix) {
    override val seedProfile: UserProfile? = null

    @Test
    fun capture_assistant() {
        waitForScreen(Routes.ONBOARDING)
        capture("10_assistant_bienvenue")
        click("onboarding_next")
        click("onboarding_next")
        capture("11_assistant_corps_erreurs")
        compose.onNodeWithTag("field_age").performTextInput("34")
        compose.onNodeWithTag("field_height").performTextInput("178")
        compose.onNodeWithTag("field_weight").performTextInput("72,5")
        click("onboarding_next")
        click("level_INTERMEDIATE")
        capture("12_assistant_niveau")
        click("onboarding_next")
        click("chip_goal_STRENGTH"); click("chip_goal_ENDURANCE")
        capture("13_assistant_objectifs")
        click("onboarding_next")
        listOf("MONDAY", "WEDNESDAY", "FRIDAY", "SATURDAY").forEach { click("chip_day_$it") }
        capture("14_assistant_disponibilites")
        click("onboarding_next"); click("onboarding_next")
        scrollAndClick("chip_area_KNEE")
        capture("15_assistant_preferences")
        click("onboarding_next")
        capture("16_assistant_recapitulatif")
    }
}

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-notnight-xxhdpi")
class PhoneLightCapture : MainScreensCaptureBase("telephone_clair")

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-notnight-xxhdpi")
class OnboardingLightCapture : OnboardingCaptureBase("telephone_clair")

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-night-xxhdpi")
class PhoneDarkCapture : MainScreensCaptureBase("telephone_sombre")

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "w1280dp-h800dp-land-night-mdpi")
class TabletDarkCapture : MainScreensCaptureBase("tablette_sombre")
