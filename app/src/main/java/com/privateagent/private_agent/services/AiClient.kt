package com.privateagent.private_agent.services

import com.privateagent.private_agent.data.model.AiProviderPreset
import com.privateagent.private_agent.data.model.ChatMessage
import com.privateagent.private_agent.data.model.ChatRole
import com.privateagent.private_agent.data.store.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class AiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun chatCompletion(
        settings: AppSettings,
        messages: List<ChatMessage>,
        systemPromptOverride: String? = null,
        onStreamToken: ((String) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val preset = AiProviderPreset.byId(settings.providerId)
        val baseUrl = settings.baseUrl.trim().trimEnd('/')
        if (baseUrl.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Base URL is empty. Configure an AI provider in Settings."))
        }
        if (preset.requiresApiKey && settings.apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("No API key set for ${preset.name}. Open Settings → AI Provider to add your key, or switch to Ollama (Local).")
            )
        }

        val endpoint = "$baseUrl/chat/completions"
        val jsonMessages = JSONArray().apply {
            val sys = (systemPromptOverride ?: settings.systemPrompt).trim()
            if (sys.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", sys))
            }
            messages.filter { it.role == ChatRole.USER || it.role == ChatRole.ASSISTANT }.takeLast(16).forEach {
                val role = if (it.role == ChatRole.USER) "user" else "assistant"
                put(JSONObject().put("role", role).put("content", it.content))
            }
        }

        val useStream = onStreamToken != null
        val payload = JSONObject().apply {
            put("model", settings.model.ifBlank { preset.defaultModel })
            put("messages", jsonMessages)
            put("temperature", settings.temperature.toDouble())
            put("max_tokens", settings.maxTokens)
            put("stream", useStream)
        }

        val reqBuilder = Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody(jsonMedia))
            .header("Content-Type", "application/json")

        if (settings.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${settings.apiKey.trim()}")
        }

        runCatching {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string()?.take(300).orEmpty()
                    throw IllegalStateException("HTTP ${resp.code}: ${errBody.ifBlank { resp.message }}")
                }
                val body = resp.body ?: throw IllegalStateException("Empty response body")
                if (!useStream) {
                    val raw = body.string()
                    val obj = JSONObject(raw)
                    obj.getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .optString("content")
                        .trim()
                } else {
                    val full = StringBuilder()
                    BufferedReader(InputStreamReader(body.byteStream())).use { reader ->
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (!line.startsWith("data:")) continue
                            val data = line.removePrefix("data:").trim()
                            if (data == "[DONE]") break
                            runCatching {
                                val delta = JSONObject(data)
                                    .getJSONArray("choices")
                                    .getJSONObject(0)
                                    .optJSONObject("delta")
                                    ?.optString("content")
                                    .orEmpty()
                                if (delta.isNotEmpty()) {
                                    full.append(delta)
                                    onStreamToken?.invoke(full.toString())
                                }
                            }
                        }
                    }
                    full.toString().trim()
                }
            }
        }
    }

    suspend fun simplePrompt(settings: AppSettings, systemPrompt: String, userPrompt: String): Result<String> {
        return chatCompletion(
            settings = settings,
            messages = listOf(ChatMessage(role = ChatRole.USER, content = userPrompt)),
            systemPromptOverride = systemPrompt
        )
    }

    fun getHttpClient(): OkHttpClient = client
}
