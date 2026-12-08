package com.fitcoach.ai.coach

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitcoach.ai.AppTestBase
import com.fitcoach.ai.core.data.assistant.AssistantConfig
import com.fitcoach.ai.core.data.assistant.AssistantConfigRepository
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.core.data.repository.UserDataEraser
import com.fitcoach.ai.navigation.Routes
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * Parcours de l'assistant dans la vraie application, face à un faux serveur intermédiaire
 * (MockWebServer) : aucun appel réel à Claude n'est fait par les tests.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class CoachFlowTest : AppTestBase() {

    @Inject lateinit var assistantConfig: AssistantConfigRepository
    @Inject lateinit var eraser: UserDataEraser

    private val server = MockWebServer().apply { start() }

    @After
    fun stopServer() = server.shutdown()

    private fun configure(c: AssistantConfig) = runBlocking {
        assistantConfig.setServer(server.url("/").toString(), "jeton-de-test-suffisamment-long")
        assistantConfig.update({ c }, assistantConfig.config.first())
    }

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    private fun openCoach() {
        waitForScreen(Routes.HOME)
        click("nav_${Routes.COACH}")
        waitForScreen(Routes.COACH)
    }

    private fun exists(tag: String) =
        compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun non_configure_puis_configuration_et_consentements() {
        openCoach()
        waitForTag("coach_not_configured")
        assertFalse(exists("coach_input"))
        lazyClick(Routes.COACH, "coach_configure")
        waitForScreen(Routes.ASSISTANT_SETTINGS)

        // Adresse non sécurisée refusée.
        compose.onNodeWithTag("assistant_url").performTextInput("http://exemple.com")
        lazyClick(Routes.ASSISTANT_SETTINGS, "assistant_save")
        waitForTag("assistant_status")
        assertEquals(0, server.requestCount)

        server.enqueue(json("""{"ok":true}"""))
        compose.onNodeWithTag("assistant_url").performTextClearance()
        compose.onNodeWithTag("assistant_url").performTextInput(server.url("/").toString().trimEnd('/'))
        compose.onNodeWithTag("assistant_token").performTextInput("jeton-de-test-suffisamment-long")
        lazyClick(Routes.ASSISTANT_SETTINGS, "assistant_save")
        eventually(10_000) { server.requestCount == 1 }
        val ping = server.takeRequest()
        assertEquals("/v1/ping", ping.path)
        assertEquals("Bearer jeton-de-test-suffisamment-long", ping.getHeader("Authorization"))
        eventually { runBlocking { assistantConfig.config.first().accessToken } == "jeton-de-test-suffisamment-long" }

        // Consentements : tout est désactivé par défaut ; les limitations exigent le profil.
        val initial = runBlocking { assistantConfig.config.first() }
        assertFalse(initial.enabled || initial.shareProfile || initial.shareProgram || initial.shareHistory || initial.shareLimitations)
        lazyClick(Routes.ASSISTANT_SETTINGS, "switch_assistant_enabled")
        eventually { runBlocking { assistantConfig.config.first().enabled } }
        lazyClick(Routes.ASSISTANT_SETTINGS, "switch_share_program")
        eventually { runBlocking { assistantConfig.config.first().shareProgram } }
        lazyClick(Routes.ASSISTANT_SETTINGS, "switch_share_limitations") // désactivé sans profil
        compose.waitForIdle()
        assertFalse(runBlocking { assistantConfig.config.first().shareLimitations })

        click("nav_back")
        waitForScreen(Routes.COACH)
        waitForTag("coach_input")
        waitForTag("coach_shared_summary")
    }

    @Test
    fun je_n_ai_que_20_minutes_proposition_confirmee_puis_appliquee() {
        configure(AssistantConfig(enabled = true, shareProfile = true, shareProgram = true, shareHistory = true))
        val target = runBlocking { planRepository.activePlan.first()!!.sessions.first { it.status == ScheduleStatus.PLANNED } }
        server.enqueue(json("""{"content":[{"type":"tool_use","id":"t1","name":"propose_session_duration",
            "input":{"schedule_id":${target.id},"minutes":20,"reason":"Seulement 20 minutes disponibles"}}],"stop_reason":"tool_use"}"""))
        server.enqueue(json("""{"content":[{"type":"text","text":"C'est fait : votre séance dure maintenant 20 minutes."}],"stop_reason":"end_turn"}"""))

        openCoach()
        lazyClick(Routes.COACH, "coach_suggestion_0")
        click("coach_send")
        eventually(10_000) { exists("proposal_accept") }
        // Rien n'est modifié avant l'accord explicite.
        assertEquals(target.prescription.plannedMinutes, runBlocking { planRepository.session(target.id).first()!!.prescription.plannedMinutes })

        lazyClick(Routes.COACH, "proposal_accept")
        eventually(10_000) { exists("proposal_applied") }
        eventually(10_000) { compose.onAllNodes(hasTestTag("coach_busy")).fetchSemanticsNodes().isEmpty() && server.requestCount == 2 }
        assertEquals(20, runBlocking { planRepository.session(target.id).first()!!.prescription.plannedMinutes })

        val first = server.takeRequest().body.readUtf8()
        assertTrue(first.contains("Je n'ai que 20 minutes aujourd'hui"))
        val second = server.takeRequest().body.readUtf8()
        assertTrue(second.contains("\"tool_result\"") && second.contains("applied"))
    }

    @Test
    fun jeton_refuse_message_clair_et_effacement_des_donnees() {
        configure(AssistantConfig(enabled = true))
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":"unauthorized"}}"""))
        openCoach()
        compose.onNodeWithTag("coach_input").performTextInput("Bonjour")
        click("coach_send")
        eventually(10_000) { exists("coach_error") }

        // Droit à l'effacement : la configuration de l'assistant (jeton compris) disparaît.
        runBlocking { eraser.eraseAll() }
        val after = runBlocking { assistantConfig.config.first() }
        assertEquals("", after.serverUrl)
        assertEquals("", after.accessToken)
        assertFalse(after.enabled)
    }
}
