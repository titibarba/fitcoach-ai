package com.fitcoach.ai.history

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.core.database.dao.TrainingDao
import com.fitcoach.ai.core.database.entity.ExerciseSetEntity
import com.fitcoach.ai.core.database.entity.WorkoutSessionEntity
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

/** Historique et statistiques à partir de séances réalisées à différentes dates. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class HistoryStatsTest : AppTestBase() {

    @Inject
    lateinit var trainingDao: TrainingDao

    private val today = LocalDate.now()
    private val daysAgo = listOf(0L, 3L, 10L, 40L)

    private fun epoch(d: LocalDate) = d.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Séances réalisées : squat gobelet (charge croissante) + course. */
    private fun seed() = runBlocking {
        daysAgo.forEachIndexed { i, ago ->
            val d = today.minusDays(ago)
            val id = trainingDao.insertSession(
                WorkoutSessionEntity(scheduleId = null, title = "Séance $i", startedAtEpochMs = epoch(d), endedAtEpochMs = epoch(d) + 2_400_000,
                    activeDurationSec = 2400, perceivedEffort = 7, notes = if (i == 0) "Très bonne séance" else "", status = "COMPLETED"),
            )
            val kg = 20.0 - ago / 10.0 * 2 // plus lourd récemment
            (1..3).forEach { n ->
                trainingDao.insertSet(ExerciseSetEntity(sessionId = id, exerciseId = "goblet_squat", exerciseOrder = 0, setNumber = n,
                    reps = 10, weightKg = kg, durationSec = null, distanceM = null, rpe = 7, completed = true, completedAtEpochMs = epoch(d)))
            }
            trainingDao.insertSet(ExerciseSetEntity(sessionId = id, exerciseId = "easy_run", exerciseOrder = 1, setNumber = 1,
                reps = null, weightKg = null, durationSec = 1200, distanceM = null, rpe = 5, completed = true, completedAtEpochMs = epoch(d)))
        }
    }

    private fun openStats() {
        waitForScreen(Routes.HOME)
        lazyClick(Routes.HOME, "quick_${Routes.STATS}")
        waitForScreen(Routes.STATS)
        waitForTag("stat_sessions", 10_000)
    }

    private fun sessionsShown(n: Int) = eventually {
        runCatching { compose.onNodeWithTag("stat_sessions").assertTextContains("$n", substring = true) }.isSuccess
    }

    @Test
    fun historique_vide_puis_rempli() {
        waitForScreen(Routes.HOME)
        lazyClick(Routes.HOME, "quick_${Routes.HISTORY}")
        waitForScreen(Routes.HISTORY)
        waitForTag("history_empty", 10_000)
        seed()
        waitForTag("history_open_stats", 10_000)
        waitForTag("history_1", 10_000) // séances insérées : identifiants 1 à 4
    }

    @Test
    fun detail_d_une_seance_realisee() {
        seed()
        waitForScreen(Routes.HOME)
        lazyClick(Routes.HOME, "quick_${Routes.HISTORY}")
        waitForTag("history_1", 10_000)
        lazyClick(Routes.HISTORY, "history_1")
        waitForScreen("history_detail")
        waitForTag("detail_notes", 10_000)
        compose.onNodeWithTag("detail_notes").assertTextContains("Très bonne séance", substring = true)
        compose.onNodeWithTag("detail_duration").assertTextContains("40 min", substring = true)
        waitForTag("detail_exercise_0")
    }

    @Test
    fun statistiques_par_periode() {
        seed()
        openStats()
        sessionsShown(3) // 30 jours par défaut : il y a 0, 3 et 10 jours
        lazyClick(Routes.STATS, "period_WEEK")
        sessionsShown(2)
        lazyClick(Routes.STATS, "period_QUARTER")
        sessionsShown(4)
        lazyClick(Routes.STATS, "period_YEAR")
        sessionsShown(4)
        compose.onNodeWithTag("stat_minutes").assertTextContains("160", substring = true)
    }

    @Test
    fun graphiques_force_charges_cardio_et_regularite() {
        seed()
        openStats()
        listOf("chart_minutes", "chart_sessions", "chart_volume", "chart_cardio", "chart_strength", "chart_load", "chart_regularity").forEach {
            compose.onNodeWithTag("list_${Routes.STATS}").performScrollToNode(androidx.compose.ui.test.hasTestTag(it))
            waitForTag(it)
        }
        // La courbe des charges montre la dernière valeur (la plus récente, 20 kg).
        compose.onNodeWithTag("chart_load_selection").assertTextContains("20 kg", substring = true)
        compose.onNodeWithTag("stats_streak").assertExists()
    }

    @Test
    fun compteurs_de_la_semaine_sur_l_accueil() {
        seed()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val thisWeek = daysAgo.count { !today.minusDays(it).isBefore(monday) }
        waitForScreen(Routes.HOME)
        eventually {
            runCatching {
                compose.onNodeWithTag("home_week_sessions").assertTextContains("$thisWeek", substring = true)
                compose.onNodeWithTag("home_week_minutes").assertTextContains("${thisWeek * 40}", substring = true)
            }.isSuccess
        }
    }

    @Test
    fun statistiques_vides_sans_seance() {
        openStats()
        waitForTag("stats_empty")
        sessionsShown(0)
    }
}
