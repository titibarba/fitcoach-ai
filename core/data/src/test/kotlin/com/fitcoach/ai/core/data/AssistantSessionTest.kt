package com.fitcoach.ai.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitcoach.ai.core.data.assistant.AssistantApiFactory
import com.fitcoach.ai.core.data.assistant.AssistantConfig
import com.fitcoach.ai.core.data.assistant.AssistantConfigRepository
import com.fitcoach.ai.core.data.assistant.AssistantSession
import com.fitcoach.ai.core.data.assistant.AssistantToolExecutor
import com.fitcoach.ai.core.data.assistant.ChatEntry
import com.fitcoach.ai.core.data.assistant.ProposalStatus
import com.fitcoach.ai.core.data.catalog.AssetExerciseCatalogSource
import com.fitcoach.ai.core.data.repository.OfflineExerciseRepository
import com.fitcoach.ai.core.data.repository.OfflineHistoryRepository
import com.fitcoach.ai.core.data.repository.OfflinePlanRepository
import com.fitcoach.ai.core.data.repository.OfflineProfileRepository
import com.fitcoach.ai.core.data.security.AesGcmCipher
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.ProfileDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import javax.crypto.KeyGenerator

/** Boucle complète de l'assistant contre un faux serveur intermédiaire (aucun appel à Claude). */
@RunWith(RobolectricTestRunner::class)
class AssistantSessionTest {

    @get:Rule val tmp = TemporaryFolder()

    private val today = LocalDate.of(2026, 12, 7) // lundi
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val server = MockWebServer()
    private lateinit var db: FitCoachDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var config: AssistantConfigRepository
    private lateinit var plans: OfflinePlanRepository
    private lateinit var session: AssistantSession
    private lateinit var recovery: com.fitcoach.ai.core.data.repository.OfflineRecoveryRepository

    @Before
    fun setUp() = runBlocking {
        server.start()
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FitCoachDatabase::class.java)
            .allowMainThreadQueries().build()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val cipher = AesGcmCipher({ key })
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val store = PreferenceDataStoreFactory.create(scope = scope, produceFile = { java.io.File(tmp.root, "t.preferences_pb") })
        config = AssistantConfigRepository(store, cipher)
        val profiles = OfflineProfileRepository(db.profileDao(), cipher)
        val exercises = OfflineExerciseRepository(db.exerciseDao(), AssetExerciseCatalogSource(ApplicationProvider.getApplicationContext()))
        plans = OfflinePlanRepository(db.trainingDao(), profiles, exercises, clock)
        val history = OfflineHistoryRepository(db.trainingDao(), exercises, ZoneOffset.UTC)
        recovery = com.fitcoach.ai.core.data.repository.OfflineRecoveryRepository(db.trainingDao(), cipher, clock)
        session = AssistantSession(config, AssistantToolExecutor(profiles, plans, history, exercises, clock, recovery), AssistantApiFactory())
        profiles.saveProfile(
            ProfileDraft(ageText = "40", heightText = "175", weightText = "80",
                goals = listOf(FitnessGoalType.STRENGTH),
                availableDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                equipment = setOf(Equipment.DUMBBELLS), limitedAreas = setOf(BodyArea.KNEE), limitationNotes = "Ménisque").toProfile(0L),
        )
        plans.generatePlan()
        configure(AssistantConfig(enabled = true, shareProfile = true, shareProgram = true, shareHistory = true, shareLimitations = false))
    }

    @After
    fun tearDown() {
        server.shutdown(); db.close(); scope.cancel()
    }

    private suspend fun configure(c: AssistantConfig) {
        config.setServer(server.url("/").toString(), "jeton-de-test-suffisamment-long")
        config.update({ c }, config.config.first())
    }

    private fun reply(stop: String, vararg blocks: String) =
        MockResponse().setHeader("Content-Type", "application/json")
            .setBody("""{"content":[${blocks.joinToString(",")}],"stop_reason":"$stop","model":"claude-opus-5-5"}""")

    private fun text(t: String) = """{"type":"text","text":"$t"}"""
    private fun toolUse(id: String, name: String, input: String = "{}") = """{"type":"tool_use","id":"$id","name":"$name","input":$input}"""

    private fun requestMessages(): JsonArray =
        Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject["messages"]!!.jsonArray

    @Test
    fun simple_reponse_et_jeton_envoye() = runBlocking {
        server.enqueue(reply("end_turn", text("Bonjour !")))
        session.send("Salut")
        val req = server.takeRequest()
        assertEquals("/v1/assistant", req.path)
        assertEquals("Bearer jeton-de-test-suffisamment-long", req.getHeader("Authorization"))
        assertEquals("Bonjour !", (session.state.value.entries.last() as ChatEntry.Assistant).text)
        assertFalse(session.state.value.busy)
    }

    @Test
    fun outil_de_lecture_et_blocs_de_reflexion_renvoyes_tels_quels() = runBlocking {
        val thinking = """{"type":"thinking","thinking":"","signature":"sig-123"}"""
        server.enqueue(reply("tool_use", thinking, toolUse("t1", "get_program")))
        server.enqueue(reply("end_turn", text("Votre prochaine séance est aujourd'hui.")))
        session.send("C'est quoi ma prochaine séance ?")
        requestMessages()
        val second = requestMessages()
        assertEquals(3, second.size)
        // Le contenu de l'assistant (réflexion comprise) est renvoyé à l'identique.
        assertEquals("sig-123", second[1].jsonObject["content"]!!.jsonArray[0].jsonObject["signature"]!!.jsonPrimitive.content)
        val result = second[2].jsonObject["content"]!!.jsonArray[0].jsonObject
        assertEquals("tool_result", result["type"]!!.jsonPrimitive.content)
        assertEquals("t1", result["tool_use_id"]!!.jsonPrimitive.content)
        val program = Json.parseToJsonElement(result["content"]!!.jsonPrimitive.content).jsonObject
        assertEquals(today.toString(), program["today"]!!.jsonPrimitive.content)
        assertTrue(program["upcoming_sessions"]!!.jsonArray.isNotEmpty())
        assertTrue(session.state.value.entries.any { it is ChatEntry.Activity })
    }

    @Test
    fun consentement_respecte_et_limitations_jamais_envoyees_sans_accord() = runBlocking {
        server.enqueue(reply("tool_use", toolUse("t1", "get_profile"), toolUse("t2", "get_training_history", """{"weeks":4}""")))
        server.enqueue(reply("end_turn", text("OK")))
        configure(AssistantConfig(enabled = true, shareProfile = true, shareProgram = false, shareHistory = false, shareLimitations = false))
        session.send("Analyse ma progression")
        requestMessages()
        val results = requestMessages()[2].jsonObject["content"]!!.jsonArray
        assertEquals(2, results.size) // tous les résultats dans un seul message
        val profile = results[0].jsonObject["content"]!!.jsonPrimitive.content
        assertTrue(profile.contains("\"fitness_level\""))
        assertFalse(profile.contains("Ménisque"))
        assertFalse(profile.contains("KNEE"))
        assertTrue(results[1].jsonObject["content"]!!.jsonPrimitive.content.contains("not_shared"))
    }

    @Test
    fun recuperation_partagee_seulement_avec_son_consentement_sans_les_remarques() = runBlocking {
        recovery.saveCheckIn(com.fitcoach.ai.core.engine.DailyCheckIn(sleepQuality = 2, fatigue = 4), "Note privée")
        server.enqueue(reply("tool_use", toolUse("t1", "get_recovery", """{"days":7}""")))
        server.enqueue(reply("end_turn", text("OK")))
        session.send("Je suis fatigué")
        requestMessages()
        assertTrue(requestMessages()[2].toString().contains("not_shared"))

        configure(AssistantConfig(enabled = true, shareRecovery = true))
        server.enqueue(reply("tool_use", toolUse("t2", "get_recovery", """{"days":7}""")))
        server.enqueue(reply("end_turn", text("OK")))
        session.send("Et maintenant ?")
        requestMessages()
        val result = requestMessages().last().jsonObject["content"]!!.jsonArray[0].jsonObject["content"]!!.jsonPrimitive.content
        assertTrue(result.contains("\"fatigue\":4") && result.contains("today_readiness"))
        assertFalse(result.contains("Note privée"))
    }

    @Test
    fun proposition_confirmee_modifie_la_seance() = runBlocking {
        val target = plans.activePlan.first()!!.sessions.first()
        server.enqueue(reply("tool_use", toolUse("t1", "propose_session_duration", """{"schedule_id":${target.id},"minutes":20,"reason":"Peu de temps"}""")))
        server.enqueue(reply("end_turn", text("C'est fait : 20 minutes.")))
        val job = scope.launch { session.send("Je n'ai que 20 minutes aujourd'hui") }
        val card = withTimeout(10_000) {
            session.state.first { s -> s.entries.any { it is ChatEntry.ProposalCard } }.entries.filterIsInstance<ChatEntry.ProposalCard>().single()
        }
        assertEquals(ProposalStatus.PENDING, card.status)
        assertEquals(target.prescription.plannedMinutes, plans.session(target.id).first()!!.prescription.plannedMinutes) // rien avant l'accord
        session.decide(card.id, accept = true)
        job.join()
        assertEquals(20, plans.session(target.id).first()!!.prescription.plannedMinutes)
        val finalCard = session.state.value.entries.filterIsInstance<ChatEntry.ProposalCard>().single()
        assertEquals(ProposalStatus.APPLIED, finalCard.status)
        requestMessages()
        val result = requestMessages()[2].jsonObject["content"]!!.jsonArray[0].jsonObject["content"]!!.jsonPrimitive.content
        assertTrue(result.contains("applied"))
    }

    @Test
    fun proposition_refusee_ne_change_rien() = runBlocking {
        val target = plans.activePlan.first()!!.sessions.first()
        server.enqueue(reply("tool_use", toolUse("t1", "propose_fatigue_adaptation", """{"schedule_id":${target.id},"level":"high","reason":"Fatigue"}""")))
        server.enqueue(reply("end_turn", text("D'accord, on garde la séance.")))
        val job = scope.launch { session.send("Je suis fatigué") }
        val card = withTimeout(10_000) {
            session.state.first { s -> s.entries.any { it is ChatEntry.ProposalCard } }.entries.filterIsInstance<ChatEntry.ProposalCard>().single()
        }
        session.decide(card.id, accept = false)
        job.join()
        assertEquals(target.prescription, plans.session(target.id).first()!!.prescription)
        requestMessages()
        assertTrue(requestMessages()[2].toString().contains("declined"))
    }

    @Test
    fun remplacement_incompatible_refuse_par_l_application() = runBlocking {
        val target = plans.activePlan.first()!!.sessions.first { s -> s.prescription.exercises.any { it.block.name == "MAIN" } }
        val main = target.prescription.exercises.first { it.block.name == "MAIN" }
        // Squat à la barre : matériel absent du profil -> refusé malgré la confirmation.
        server.enqueue(reply("tool_use", toolUse("t1", "propose_exercise_replacement",
            """{"schedule_id":${target.id},"exercise_id":"${main.exerciseId}","replacement_exercise_id":"bb_back_squat","reason":"x"}""")))
        server.enqueue(reply("end_turn", text("Désolé.")))
        val job = scope.launch { session.send("Remplace par un squat à la barre") }
        val card = withTimeout(10_000) {
            session.state.first { s -> s.entries.any { it is ChatEntry.ProposalCard } }.entries.filterIsInstance<ChatEntry.ProposalCard>().single()
        }
        session.decide(card.id, accept = true)
        job.join()
        assertEquals(ProposalStatus.FAILED, session.state.value.entries.filterIsInstance<ChatEntry.ProposalCard>().single().status)
        assertEquals(target.prescription, plans.session(target.id).first()!!.prescription)
    }

    @Test
    fun erreurs_reseau_et_serveur_sans_perte_de_coherence() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":"unauthorized"}}"""))
        session.send("Bonjour")
        assertTrue((session.state.value.entries.last() as ChatEntry.Error).text.contains("Jeton"))
        // Message suivant : la conversation envoyée ne contient pas le message en échec.
        server.takeRequest()
        server.enqueue(reply("end_turn", text("Rebonjour")))
        session.send("Bonjour encore")
        assertEquals(1, requestMessages().size)
    }

    @Test
    fun refus_de_securite_affiche_proprement() = runBlocking {
        server.enqueue(reply("refusal"))
        session.send("…")
        assertTrue((session.state.value.entries.last() as ChatEntry.Error).text.contains("ne peut pas"))
    }

    @Test
    fun non_configure_aucun_appel_reseau() = runBlocking {
        configure(AssistantConfig(enabled = false))
        session.send("Bonjour")
        assertEquals(0, server.requestCount)
        assertTrue(session.state.value.entries.last() is ChatEntry.Error)
    }

    @Test
    fun adresse_http_refusee_sauf_locale() {
        assertTrue(AssistantConfig.isValidServerUrl("https://fitcoach.example.workers.dev"))
        assertTrue(AssistantConfig.isValidServerUrl("http://10.0.2.2:8787"))
        assertFalse(AssistantConfig.isValidServerUrl("http://exemple.com"))
        assertFalse(AssistantConfig.isValidServerUrl("https://"))
    }
}
