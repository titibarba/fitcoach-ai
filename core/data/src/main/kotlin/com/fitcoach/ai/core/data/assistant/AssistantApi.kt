package com.fitcoach.ai.core.data.assistant

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Appels au serveur intermédiaire (l'adresse est configurée par l'utilisateur, d'où @Url). */
interface AssistantApi {
    @POST
    suspend fun send(@Url url: String, @Header("Authorization") authorization: String, @Body body: JsonObject): JsonObject

    @GET
    suspend fun health(@Url url: String): JsonObject

    /** Vérifie le jeton de l'application sans appeler le service d'IA. */
    @GET
    suspend fun ping(@Url url: String, @Header("Authorization") authorization: String): JsonObject
}

@Singleton
class AssistantApiFactory @Inject constructor() {
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    val api: AssistantApi by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            // Une réponse avec réflexion et outils peut prendre du temps.
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl("https://localhost/") // remplacée par @Url à chaque appel
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AssistantApi::class.java)
    }
}
