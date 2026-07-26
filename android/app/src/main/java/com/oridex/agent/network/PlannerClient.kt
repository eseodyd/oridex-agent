package com.oridex.agent.network

import com.oridex.agent.BuildConfig
import com.oridex.agent.agent.AgentAction
import com.oridex.agent.agent.PlanRequestDto
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class PlannerClient(
    private val endpoint: String,
    private val token: String,
    private val httpClient: OkHttpClient = defaultClient,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun nextAction(request: PlanRequestDto): AgentAction = withContext(Dispatchers.IO) {
        val baseUrl = endpoint.trim().trimEnd('/').toHttpUrlOrNull()
            ?: throw IOException("플래너 서버 URL이 올바르지 않습니다.")
        if (!BuildConfig.DEBUG && !baseUrl.isHttps) {
            throw IOException("릴리스 빌드는 HTTPS 플래너 서버만 허용합니다.")
        }

        val url = baseUrl.newBuilder()
            .addPathSegments("v1/next-action")
            .build()
        val body = json.encodeToString(request)
            .toRequestBody(JSON_MEDIA_TYPE)
        val builder = Request.Builder()
            .url(url)
            .post(body)
            .header("Accept", "application/json")
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }

        httpClient.newCall(builder.build()).execute().use { response ->
            parseResponse(response)
        }
    }

    private fun parseResponse(response: Response): AgentAction {
        val body = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            throw IOException("플래너 서버 오류 ${response.code}: ${body.take(300)}")
        }
        return try {
            json.decodeFromString(body)
        } catch (error: Exception) {
            throw IOException("플래너 응답을 해석할 수 없습니다.", error)
        }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        val defaultClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .build()
    }
}
