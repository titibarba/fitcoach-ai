package com.fitcoach.ai.recovery

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.core.data.health.HealthAvailability
import com.fitcoach.ai.core.data.repository.PreferencesRepository
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.core.database.dao.TrainingDao
import com.fitcoach.ai.core.engine.ObjectiveDay
import com.fitcoach.ai.di.FakeHealthDataSource
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class RecoveryFlowTest : AppTestBase() {

    @Inject lateinit var fakeHealth: FakeHealthDataSource
    @Inject lateinit var trainingDao: TrainingDao
    @Inject lateinit var preferences: PreferencesRepository

    private val today: LocalDate get() = LocalDate.now()

    private fun openRecovery() {
        waitForScreen(Routes.HOME)
        lazyClick(Routes.HOME, "quick_${Routes.RECOVERY}")
        waitForScreen(Routes.RECOVERY)
        waitForTag("recovery_readiness")
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** Place la prochaine séance prévue aujourd'hui (le programme ne contient jamais de date passée). */
    private fun sessionToday(): Long = runBlocking {
        val plan = planRepository.activePlan.first()!!
        plan.sessions.firstOrNull { it.date == today && it.status == ScheduleStatus.PLANNED }?.id
            ?: plan.sessions.first { it.status == ScheduleStatus.PLANNED }.id.also { planRepository.moveSession(it, today) }
    }

    @Test
    fun accueil_invite_a_indiquer_sa_forme_avant_la_seance_du_jour() {
        sessionToday()
        waitForScreen(Routes.HOME)
        eventually { exists("home_readiness") }
        lazyClick(Routes.HOME, "home_readiness")
        waitForScreen(Routes.RECOVERY)
    }

    @Test
    fun ressenti_du_jour_enregistre_et_chiffre() {
        openRecovery()
        compose.onNodeWithTag("recovery_readiness_label").assertTextContains("Comment vous sentez-vous", substring = true)
        listOf("sleep_4", "fatigue_2", "soreness_2", "energy_4", "motivation_5").forEach { lazyClick(Routes.RECOVERY, "checkin_$it") }
        compose.onNodeWithTag("list_${Routes.RECOVERY}").performScrollToNode(hasTestTag("checkin_notes"))
        compose.onNodeWithTag("checkin_notes").performTextInput("Bonne nuit")
        lazyClick(Routes.RECOVERY, "checkin_save")
        eventually { runBlocking { trainingDao.recoveryLog(today.toEpochDay()) } != null }
        val row = runBlocking { trainingDao.recoveryLog(today.toEpochDay()) }!!
        assertEquals(4, row.sleepQuality)
        assertEquals(5, row.motivation)
        assertFalse(row.notesCipherText!!.contains("Bonne nuit"))
        compose.onNodeWithTag("list_${Routes.RECOVERY}").performScrollToIndex(0)
        eventually { runCatching { compose.onNodeWithTag("recovery_readiness_label").assertTextContains("Bonne forme") }.isSuccess }
    }

    @Test
    fun symptome_d_alerte_arret_911_et_seance_annulee() {
        val id = sessionToday()
        openRecovery()
        lazyClick(Routes.RECOVERY, "symptom_CHEST_PAIN")
        lazyClick(Routes.RECOVERY, "checkin_save")
        eventually { runCatching { compose.onNodeWithTag("recovery_readiness_label").assertTextContains("Arrêt recommandé") }.isSuccess }
        assertTrue(compose.onAllNodes(hasText("911", substring = true)).fetchSemanticsNodes().isNotEmpty())
        lazyClick(Routes.RECOVERY, "recovery_adapt_today")
        eventually { runBlocking { planRepository.session(id).first() }!!.status == ScheduleStatus.SKIPPED }
    }

    @Test
    fun fatigue_importante_seance_remplacee_par_recuperation_active() {
        val id = sessionToday()
        openRecovery()
        listOf("sleep_1", "fatigue_5", "soreness_4", "energy_1").forEach { lazyClick(Routes.RECOVERY, "checkin_$it") }
        lazyClick(Routes.RECOVERY, "checkin_save")
        eventually { runCatching { compose.onNodeWithTag("recovery_readiness_label").assertTextContains("Fatigue importante") }.isSuccess }
        lazyClick(Routes.RECOVERY, "recovery_adapt_today")
        eventually { runBlocking { planRepository.session(id).first() }!!.prescription.title == "Récupération active" }
    }

    @Test
    fun health_connect_consentement_import_puis_deconnexion() {
        fakeHealth.data = (0L..6L).map { ObjectiveDay(today.minusDays(it), restingHeartRate = if (it == 0L) 70 else 56, sleepMinutes = 450) }
        openRecovery()
        lazyClick(Routes.RECOVERY, "health_connect")
        // Consentement enregistré, autorisations accordées, mesures importées.
        eventually(10_000) { runBlocking { trainingDao.recoveryLog(today.toEpochDay()) }?.restingHeartRate == 70 }
        assertTrue(runBlocking { preferences.preferences.first().healthConnectConsent })
        waitForTag("health_connected")
        compose.onNodeWithTag("list_${Routes.RECOVERY}").performScrollToIndex(0)
        // FC au repos bien au-dessus de la moyenne : indicateur à surveiller, forme moyenne.
        eventually { runCatching { compose.onNodeWithTag("recovery_readiness_label").assertTextContains("Forme moyenne") }.isSuccess }
        assertTrue(compose.onAllNodes(hasText("pas un diagnostic", substring = true)).fetchSemanticsNodes().isNotEmpty())

        lazyClick(Routes.RECOVERY, "health_disconnect")
        eventually { !runBlocking { preferences.preferences.first().healthConnectConsent } }
        eventually { runBlocking { trainingDao.recoveryLog(today.toEpochDay()) } == null }
        assertTrue(fakeHealth.revoked)
    }

    @Test
    fun autorisations_refusees_aucune_lecture() {
        fakeHealth.grantOnRequest = emptySet()
        fakeHealth.data = listOf(ObjectiveDay(today, 60, 400))
        openRecovery()
        lazyClick(Routes.RECOVERY, "health_connect")
        waitForTag("health_permissions")
        waitForTag("health_message")
        assertNull(runBlocking { trainingDao.recoveryLog(today.toEpochDay()) })
    }

    @Test
    fun health_connect_absent_proposition_d_installation() {
        fakeHealth.available = HealthAvailability.NEEDS_INSTALL
        openRecovery()
        compose.onNodeWithTag("list_${Routes.RECOVERY}").performScrollToNode(hasTestTag("health_install"))
        assertTrue(exists("health_install"))
        assertFalse(exists("health_connect"))
    }
}
