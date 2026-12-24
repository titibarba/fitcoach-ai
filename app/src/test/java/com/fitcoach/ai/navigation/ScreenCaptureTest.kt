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

    @javax.inject.Inject
    lateinit var assistantConfig: com.fitcoach.ai.core.data.assistant.AssistantConfigRepository

    @Test
    fun capture_coach() {
        val server = okhttp3.mockwebserver.MockWebServer().apply { start() }
        try {
            kotlinx.coroutines.runBlocking {
                assistantConfig.setServer(server.url("/").toString(), "jeton-de-capture-assez-long")
                assistantConfig.update({ com.fitcoach.ai.core.data.assistant.AssistantConfig(enabled = true, shareProfile = true, shareProgram = true, shareHistory = true) }, assistantConfig.config.first())
            }
            val target = kotlinx.coroutines.runBlocking { planRepository.activePlan.first() }!!.sessions
                .first { it.status == com.fitcoach.ai.core.data.repository.ScheduleStatus.PLANNED }
            fun json(b: String) = okhttp3.mockwebserver.MockResponse().setHeader("Content-Type", "application/json").setBody(b)
            server.enqueue(json("""{"content":[{"type":"text","text":"Pas de souci : je vous propose une version courte de votre prochaine séance, en gardant les exercices principaux."},{"type":"tool_use","id":"t1","name":"get_program","input":{}}],"stop_reason":"tool_use"}"""))
            server.enqueue(json("""{"content":[{"type":"tool_use","id":"t2","name":"propose_session_duration","input":{"schedule_id":${target.id},"minutes":20,"reason":"Vous n'avez que 20 minutes : échauffement réduit, exercices principaux conservés."}}],"stop_reason":"tool_use"}"""))
            open(Routes.COACH)
            waitForTag("coach_suggestion_0")
            capture("20_coach_accueil")
            compose.onNodeWithTag("coach_input").performTextInput("Je n'ai que 20 minutes aujourd'hui")
            click("coach_send")
            eventually(15_000) { compose.onAllNodes(hasTestTag("proposal_accept")).fetchSemanticsNodes().isNotEmpty() }
            compose.waitForIdle(); compose.waitForIdle()
            capture("21_coach_proposition")
            click("coach_open_settings")
            waitForScreen(Routes.ASSISTANT_SETTINGS)
            capture("22_assistant_reglages")
        } finally {
            server.shutdown()
        }
    }

    @javax.inject.Inject
    lateinit var recoveryRepository: com.fitcoach.ai.core.data.repository.RecoveryRepository

    @Test
    fun capture_recuperation() {
        val today = java.time.LocalDate.now()
        kotlinx.coroutines.runBlocking {
            recoveryRepository.importObjective((1L..20L).map {
                com.fitcoach.ai.core.engine.ObjectiveDay(today.minusDays(it), 54 + (it % 4).toInt(), 400 + ((it * 37) % 90).toInt())
            } + com.fitcoach.ai.core.engine.ObjectiveDay(today, 63, 335))
            recoveryRepository.saveCheckIn(com.fitcoach.ai.core.engine.DailyCheckIn(sleepQuality = 2, fatigue = 4, soreness = 3, energy = 3, motivation = 4), null)
            val plan = planRepository.activePlan.first()!!
            if (plan.sessions.none { it.date == today && it.status == com.fitcoach.ai.core.data.repository.ScheduleStatus.PLANNED }) {
                planRepository.moveSession(plan.sessions.first { it.status == com.fitcoach.ai.core.data.repository.ScheduleStatus.PLANNED }.id, today)
            }
        }
        waitForScreen(Routes.HOME)
        lazyClick(Routes.HOME, "quick_${Routes.RECOVERY}")
        waitForScreen(Routes.RECOVERY)
        eventually(15_000) { compose.onAllNodes(hasTestTag("recovery_adapt_today")).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        capture("23_recuperation")
        compose.onNodeWithTag("list_${Routes.RECOVERY}").performScrollToNode(hasTestTag("chart_readiness"))
        compose.waitForIdle()
        capture("24_recuperation_tendances")
    }

    @javax.inject.Inject
    lateinit var nutritionRepository: com.fitcoach.ai.core.data.repository.NutritionRepository

    @javax.inject.Inject
    lateinit var captureTrainingDao: com.fitcoach.ai.core.database.dao.TrainingDao

    @Test
    fun capture_nutrition() {
        val today = java.time.LocalDate.now()
        kotlinx.coroutines.runBlocking {
            nutritionRepository.enable(com.fitcoach.ai.core.engine.NutritionScreening())
            (1L..13L).forEach { d ->
                captureTrainingDao.upsertHydration(com.fitcoach.ai.core.database.entity.HydrationLogEntity(
                    epochDay = today.minusDays(d).toEpochDay(), waterMl = 1500 + ((d * 173) % 1000).toInt()))
            }
            listOf(42L to 74.1, 28L to 73.6, 14L to 73.4).forEach { (d, kg) ->
                captureTrainingDao.insertMeasurement(com.fitcoach.ai.core.database.entity.BodyMeasurementEntity(
                    epochDay = today.minusDays(d).toEpochDay(), weightKg = kg, bodyFatPercent = null, waistCm = null, source = "MANUAL"))
            }
            nutritionRepository.logWeight(72.9)
            nutritionRepository.addWater(1250)
        }
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROFILE}")
        lazyClick(Routes.PROFILE, "profile_link_${Routes.NUTRITION}")
        waitForScreen(Routes.NUTRITION)
        waitForTag("nutrition_energy", 15_000)
        compose.waitForIdle()
        capture("25_nutrition")
        compose.onNodeWithTag("list_${Routes.NUTRITION}").performScrollToNode(hasTestTag("chart_weight"))
        compose.waitForIdle()
        capture("26_nutrition_suivi")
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

    @javax.inject.Inject
    lateinit var trainingDao: com.fitcoach.ai.core.database.dao.TrainingDao

    @Test
    fun capture_historique_et_statistiques() {
        // Six semaines de séances réelles simulées (charges croissantes), pour illustrer les graphiques.
        kotlinx.coroutines.runBlocking {
            val today = java.time.LocalDate.now()
            (0 until 14).forEach { i ->
                val d = today.minusDays(i * 3L)
                val ms = d.atTime(18, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                val id = trainingDao.insertSession(com.fitcoach.ai.core.database.entity.WorkoutSessionEntity(
                    scheduleId = null, title = if (i % 2 == 0) "Corps entier" else "Endurance fondamentale", startedAtEpochMs = ms,
                    endedAtEpochMs = ms + 2_000_000, activeDurationSec = 1800 + (i % 3) * 600, perceivedEffort = 6 + i % 3,
                    notes = "", status = "COMPLETED"))
                if (i % 2 == 0) (1..3).forEach { n ->
                    trainingDao.insertSet(com.fitcoach.ai.core.database.entity.ExerciseSetEntity(sessionId = id, exerciseId = "goblet_squat",
                        exerciseOrder = 0, setNumber = n, reps = 10, weightKg = 24.0 - i, durationSec = null, distanceM = null, rpe = 7,
                        completed = true, completedAtEpochMs = ms))
                } else trainingDao.insertSet(com.fitcoach.ai.core.database.entity.ExerciseSetEntity(sessionId = id, exerciseId = "easy_run",
                    exerciseOrder = 0, setNumber = 1, reps = null, weightKg = null, durationSec = 1500 + i * 30, distanceM = null, rpe = 5,
                    completed = true, completedAtEpochMs = ms))
            }
        }
        waitForScreen(Routes.HOME)
        waitForTag("home_next_session", 15_000)
        eventually(15_000) {
            runCatching { compose.onNodeWithTag("home_week_sessions").assertTextContains("0").let { false } }.getOrDefault(true)
        }
        compose.waitForIdle()
        capture("13_accueil_avec_donnees")
        lazyClick(Routes.HOME, "quick_${Routes.HISTORY}")
        waitForTag("history_open_stats", 15_000)
        compose.waitForIdle()
        capture("14_historique")
        click("nav_back")
        eventually(15_000) { compose.onAllNodes(hasTestTag("screen_history")).fetchSemanticsNodes().isEmpty() }
        lazyClick(Routes.HOME, "quick_${Routes.STATS}")
        waitForTag("chart_minutes", 15_000)
        compose.waitForIdle()
        capture("15_statistiques")
        compose.onNodeWithTag("list_${Routes.STATS}").performScrollToNode(hasTestTag("chart_load"))
        compose.waitForIdle()
        capture("16_statistiques_force")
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
