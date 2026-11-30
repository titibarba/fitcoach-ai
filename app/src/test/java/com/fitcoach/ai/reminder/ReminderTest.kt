package com.fitcoach.ai.reminder

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.core.data.repository.PreferencesRepository
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.feature.settings.formatMinuteOfDay
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject

class ReminderLogicTest {
    @Test
    fun prochain_declenchement() {
        val now = LocalDateTime.of(2026, 11, 30, 9, 0)
        assertEquals(LocalDateTime.of(2026, 11, 30, 18, 0), ReminderLogic.nextTrigger(now, 18 * 60))
        assertEquals(LocalDateTime.of(2026, 12, 1, 7, 30), ReminderLogic.nextTrigger(now, 7 * 60 + 30))
        assertEquals(LocalDateTime.of(2026, 12, 1, 9, 0), ReminderLogic.nextTrigger(now, 9 * 60))
    }

    @Test
    fun format_heure() {
        assertEquals("7 h 05", formatMinuteOfDay(425))
        assertEquals("18 h 00", formatMinuteOfDay(1080))
    }
}

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ReminderWorkerTest : AppTestBase() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun initWork() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun notifications() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications

    private fun runWorker(): ListenableWorker.Result = runBlocking {
        TestListenableWorkerBuilder<SessionReminderWorker>(app).build().doWork()
    }

    @Test
    fun rappel_envoye_un_jour_de_seance_et_replanifie() {
        runBlocking { preferencesRepository.setReminders(true, 18 * 60) }
        val today = LocalDate.now()
        val plan = runBlocking { planRepository.activePlan.first() }!!
        val todays = plan.sessions.firstOrNull { it.date == today }
        assertEquals(ListenableWorker.Result.success(), runWorker())
        if (todays != null) {
            assertEquals(1, notifications().size)
        } else {
            assertTrue(notifications().isEmpty())
        }
        val work = WorkManager.getInstance(app).getWorkInfosForUniqueWork(ReminderScheduler.WORK_NAME).get()
        assertTrue(work.any { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun aucun_rappel_si_desactive_ou_jour_de_repos() {
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertTrue(notifications().isEmpty())
        val plan = runBlocking { planRepository.activePlan.first() }!!
        assertNull(ReminderLogic.message(plan, LocalDate.of(1990, 1, 1)))
        val s = plan.sessions.first()
        runBlocking { planRepository.setStatus(s.id, ScheduleStatus.SKIPPED) }
        val after = runBlocking { planRepository.activePlan.first() }!!
        assertNull(ReminderLogic.message(after, s.date))
    }

    @Test
    fun activation_depuis_les_parametres() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.PROFILE}")
        lazyClick(Routes.PROFILE, "profile_link_${Routes.SETTINGS}")
        waitForScreen(Routes.SETTINGS)
        // L'interrupteur est dans un ListItem (sémantique fusionnée) : vrai toucher après défilement.
        compose.onNodeWithTag("list_${Routes.SETTINGS}").performScrollToNode(hasTestTag("delete_all_data"))
        compose.waitForIdle() // laisser le défilement se terminer avant de toucher
        compose.onNodeWithTag("switch_reminders").performClick()
        compose.waitForIdle()
        eventually { runBlocking { preferencesRepository.preferences.first() }.remindersEnabled }
        eventually {
            WorkManager.getInstance(app).getWorkInfosForUniqueWork(ReminderScheduler.WORK_NAME).get()
                .any { it.state == WorkInfo.State.ENQUEUED }
        }
    }
}
