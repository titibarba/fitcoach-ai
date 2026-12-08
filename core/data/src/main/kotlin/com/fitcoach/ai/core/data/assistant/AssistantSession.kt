package com.fitcoach.ai.core.data.assistant

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import retrofit2.HttpException
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

enum class ProposalStatus { PENDING, APPLIED, DECLINED, FAILED }

/** Élément affiché dans la conversation. */
sealed interface ChatEntry {
    val id: Long
    data class User(override val id: Long, val text: String) : ChatEntry
    data class Assistant(override val id: Long, val text: String) : ChatEntry
    data class Activity(override val id: Long, val label: String) : ChatEntry
    data class ProposalCard(override val id: Long, val proposal: Proposal, val status: ProposalStatus, val result: String? = null) : ChatEntry
    data class Error(override val id: Long, val text: String) : ChatEntry
}

data class AssistantUiState(
    val entries: List<ChatEntry> = emptyList(),
    val busy: Boolean = false,
    /** Dernière réponse textuelle de l'assistant (lecture vocale). */
    val lastReply: ChatEntry.Assistant? = null,
)

/**
 * Conversation avec l'assistant. La boucle d'outils tourne sur le téléphone : le serveur ne voit que
 * les résultats d'outils autorisés. La conversation reste en mémoire (pas d'enregistrement sur disque).
 * Le contenu brut des réponses (blocs de réflexion compris) est renvoyé tel quel au tour suivant.
 */
@Singleton
class AssistantSession @Inject constructor(
    private val configRepository: AssistantConfigRepository,
    private val executor: AssistantToolExecutor,
    private val apiFactory: AssistantApiFactory,
) {
    private val _state = MutableStateFlow(AssistantUiState())
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    private val history = mutableListOf<JsonObject>()
    private val decisions = mutableMapOf<Long, CompletableDeferred<Boolean>>()
    private val ids = AtomicLong(1)
    private val mutex = Mutex()

    /** Les échanges survivent à la navigation entre les écrans (portée de l'application). */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    /** Envoie un message en arrière-plan ; ignoré si une réponse est déjà en cours. */
    fun submit(text: String): Boolean {
        if (_state.value.busy || job?.isActive == true || text.isBlank()) return false
        job = scope.launch { send(text) }
        return true
    }

    private fun add(entry: ChatEntry) = _state.update { it.copy(entries = it.entries + entry) }
    private fun replace(id: Long, transform: (ChatEntry) -> ChatEntry) =
        _state.update { s -> s.copy(entries = s.entries.map { if (it.id == id) transform(it) else it }) }

    /** Réponse de l'utilisateur à une carte de proposition. */
    fun decide(entryId: Long, accept: Boolean) {
        decisions.remove(entryId)?.complete(accept)
    }

    fun clear() {
        job?.cancel()
        job = null
        decisions.values.forEach { it.complete(false) }
        decisions.clear()
        history.clear()
        _state.value = AssistantUiState()
    }

    suspend fun send(text: String) = mutex.withLock {
        val message = text.trim()
        if (message.isEmpty()) return@withLock
        val config = configRepository.config.first()
        add(ChatEntry.User(ids.getAndIncrement(), message))
        if (!config.isConfigured) {
            add(ChatEntry.Error(ids.getAndIncrement(), "L'assistant n'est pas configuré. Renseignez le serveur et activez-le dans Paramètres."))
            return@withLock
        }
        val checkpoint = history.size
        history += buildJsonObject {
            put("role", "user")
            put("content", buildJsonArray { add(buildJsonObject { put("type", "text"); put("text", message) }) })
        }
        _state.update { it.copy(busy = true) }
        try {
            runLoop(config)
        } catch (e: CancellationException) {
            while (history.size > checkpoint) history.removeAt(history.lastIndex)
            throw e
        } catch (e: Exception) {
            // Conversation remise dans un état cohérent : le message pourra être renvoyé.
            while (history.size > checkpoint) history.removeAt(history.lastIndex)
            add(ChatEntry.Error(ids.getAndIncrement(), errorMessage(e)))
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    private suspend fun runLoop(config: AssistantConfig) {
        repeat(MAX_STEPS) {
            val reply = apiFactory.api.send(
                url = config.serverUrl + "/v1/assistant",
                authorization = "Bearer ${config.accessToken}",
                body = buildJsonObject { put("messages", JsonArray(history.toList())) },
            )
            val content = reply["content"] as? JsonArray ?: JsonArray(emptyList())
            val stopReason = (reply["stop_reason"] as? JsonPrimitive)?.contentOrNull
            history += buildJsonObject { put("role", "assistant"); put("content", content) }

            val text = content.mapNotNull { it.jsonObject.takeIf { b -> b.type() == "text" }?.get("text")?.let { t -> (t as JsonPrimitive).content } }
                .joinToString("\n").trim()
            if (text.isNotEmpty()) {
                val entry = ChatEntry.Assistant(ids.getAndIncrement(), text)
                add(entry)
                _state.update { it.copy(lastReply = entry) }
            }
            when (stopReason) {
                "tool_use" -> history += buildJsonObject {
                    put("role", "user")
                    put("content", JsonArray(runTools(content, config)))
                }
                "pause_turn" -> Unit
                "refusal" -> {
                    add(ChatEntry.Error(ids.getAndIncrement(), "L'assistant ne peut pas répondre à cette demande."))
                    return
                }
                "max_tokens" -> {
                    add(ChatEntry.Error(ids.getAndIncrement(), "Réponse interrompue (trop longue). Reformulez ou demandez un résumé."))
                    return
                }
                else -> return
            }
        }
        add(ChatEntry.Error(ids.getAndIncrement(), "Demande trop complexe : reformulez-la en plusieurs étapes."))
    }

    /** Exécute chaque appel d'outil ; tous les résultats sont renvoyés dans un seul message. */
    private suspend fun runTools(content: JsonArray, config: AssistantConfig): List<JsonElement> =
        content.map { it.jsonObject }.filter { it.type() == "tool_use" }.map { block ->
            val name = (block["name"] as JsonPrimitive).content
            val toolUseId = (block["id"] as JsonPrimitive).content
            val input = block["input"] as? JsonObject ?: JsonObject(emptyMap())
            val outcome = if (executor.isProposal(name)) proposal(name, input, config) else {
                add(ChatEntry.Activity(ids.getAndIncrement(), executor.activityLabel(name)))
                executor.read(name, input, config)
            }
            buildJsonObject {
                put("type", "tool_result")
                put("tool_use_id", toolUseId)
                put("content", outcome.json)
                if (outcome.isError) put("is_error", true)
            }
        }

    private suspend fun proposal(name: String, input: JsonObject, config: AssistantConfig): ToolOutcome {
        val proposal = executor.describeProposal(name, input, config)
            ?: return ToolOutcome("""{"status":"not_shared","category":"program","message":"Modifier le programme nécessite l'accès au programme, non autorisé."}""")
        val entryId = ids.getAndIncrement()
        val decision = CompletableDeferred<Boolean>()
        decisions[entryId] = decision
        add(ChatEntry.ProposalCard(entryId, proposal, ProposalStatus.PENDING))
        // L'action n'est exécutée qu'après le choix explicite de l'utilisateur.
        if (!decision.await()) {
            replace(entryId) { (it as ChatEntry.ProposalCard).copy(status = ProposalStatus.DECLINED) }
            return ToolOutcome("""{"status":"declined","message":"L'utilisateur a refusé cette modification."}""")
        }
        val outcome = executor.apply(name, input)
        val applied = outcome.json.contains("\"applied\"")
        val message = runCatching { (kotlinx.serialization.json.Json.parseToJsonElement(outcome.json).jsonObject["message"] as JsonPrimitive).content }.getOrNull()
        replace(entryId) { (it as ChatEntry.ProposalCard).copy(status = if (applied) ProposalStatus.APPLIED else ProposalStatus.FAILED, result = message) }
        return outcome
    }

    /** Teste l'adresse et le jeton enregistrés. Retourne null si tout va bien, sinon un message. */
    suspend fun testConnection(): String? {
        val config = configRepository.config.first()
        if (!AssistantConfig.isValidServerUrl(config.serverUrl)) return "Adresse invalide : elle doit commencer par https://"
        if (config.accessToken.length < 16) return "Jeton d'accès manquant ou trop court (16 caractères minimum)."
        return try {
            apiFactory.api.ping(config.serverUrl + "/v1/ping", "Bearer ${config.accessToken}")
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage(e)
        }
    }

    private fun errorMessage(e: Exception): String = when (e) {
        is HttpException -> when (e.code()) {
            401 -> "Jeton d'accès refusé par le serveur. Vérifiez-le dans Paramètres."
            429 -> "Trop de demandes pour le moment. Réessayez dans une minute."
            413 -> "Conversation trop longue : effacez-la pour recommencer."
            else -> "Le serveur de l'assistant a répondu par une erreur (${e.code()}). Réessayez plus tard."
        }
        is IOException -> "Assistant injoignable. Vérifiez votre connexion Internet. Le reste de l'application fonctionne hors ligne."
        else -> "Une erreur inattendue est survenue avec l'assistant."
    }

    private fun JsonObject.type() = (this["type"] as? JsonPrimitive)?.contentOrNull

    companion object {
        /** Nombre maximal d'allers-retours d'outils pour un message. */
        const val MAX_STEPS = 10
    }
}
