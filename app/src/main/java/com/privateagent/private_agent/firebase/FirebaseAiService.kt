package com.privateagent.private_agent.firebase

import android.graphics.Bitmap
import android.util.Log
import androidx.core.graphics.scale
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.privateagent.private_agent.data.model.ChatMessage
import com.privateagent.private_agent.data.model.ChatRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "FirebaseAiService"
private const val PRIMARY_TIMEOUT_MS = 15_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val FAST_TIMEOUT_MS = 25_000L
private const val MAX_CACHE_SIZE = 12

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private data class ModelKey(
    val modelName: String,
    val level: ThinkingLevel,
    val systemPrompt: String,
    val maxOutputTokens: Int?
)

class FirebaseAiService {

    private val modelCache = ConcurrentHashMap<ModelKey, GenerativeModel>()

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: String?,
        maxOutputTokens: Int?
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            if (maxOutputTokens != null) {
                this.maxOutputTokens = maxOutputTokens
            }
        },
        systemInstruction = systemInstruction?.takeIf { it.isNotBlank() }?.let {
            content { text(it) }
        }
    )

    private fun getOrCreateModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: String?,
        maxOutputTokens: Int? = null
    ): GenerativeModel {
        val normalizedSys = systemInstruction.orEmpty().trim()
        val key = ModelKey(modelName, level, normalizedSys, maxOutputTokens)
        modelCache[key]?.let { return it }
        if (modelCache.size >= MAX_CACHE_SIZE) {
            modelCache.keys.firstOrNull()?.let { modelCache.remove(it) }
        }
        val created = createModel(modelName, level, normalizedSys.ifBlank { null }, maxOutputTokens)
        return modelCache.putIfAbsent(key, created) ?: created
    }

    private val defaultPrimaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, null, null)
    }

    private val defaultFallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, null, null)
    }

    private fun resolveModels(
        systemPrompt: String?,
        maxOutputTokens: Int?
    ): Pair<GenerativeModel, GenerativeModel> {
        return if (systemPrompt.isNullOrBlank() && maxOutputTokens == null) {
            defaultPrimaryModel to defaultFallbackModel
        } else {
            val primary = getOrCreateModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt, maxOutputTokens)
            val fallback = getOrCreateModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt, maxOutputTokens)
            primary to fallback
        }
    }

    private fun resolveFastModel(
        systemPrompt: String?,
        maxOutputTokens: Int?
    ): GenerativeModel {
        return if (systemPrompt.isNullOrBlank() && maxOutputTokens == null) {
            defaultFallbackModel
        } else {
            getOrCreateModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt, maxOutputTokens)
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun chatStream(
        messages: List<ChatMessage>,
        systemPrompt: String?,
        fastMode: Boolean = false,
        maxHistoryMessages: Int = if (fastMode) 6 else 10,
        maxOutputTokens: Int? = if (fastMode) 768 else null,
        onStreamToken: ((String) -> Unit)? = null
    ): Result<String> {
        val convo = messages
            .filter { it.role == ChatRole.USER || it.role == ChatRole.ASSISTANT }
            .takeLast(maxHistoryMessages.coerceAtLeast(1))
        val lastUser = convo.lastOrNull { it.role == ChatRole.USER }?.content
            ?: return Result.failure(IllegalArgumentException("No user message provided."))
        val history: List<Content> = convo.dropLast(1).map { msg ->
            val role = if (msg.role == ChatRole.USER) "user" else "model"
            content(role) { text(msg.content) }
        }

        val streamBlock: suspend (GenerativeModel) -> String = { model ->
            val buffer = StringBuilder()
            val chat = model.startChat(history = history)
            chat.sendMessageStream(lastUser).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamToken?.invoke(buffer.toString())
                }
            }
            buffer.toString().trim()
        }

        return try {
            val reply = if (fastMode) {
                val fastModel = resolveFastModel(systemPrompt, maxOutputTokens)
                withTimeout(FAST_TIMEOUT_MS) { streamBlock(fastModel) }
            } else {
                val (primary, fallback) = resolveModels(systemPrompt, maxOutputTokens)
                runWithFallback(primary, fallback, streamBlock)
            }
            if (reply.isNotBlank()) Result.success(reply)
            else Result.failure(IllegalStateException("Gemini returned an empty response."))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase AI chat timed out", e)
            Result.failure(IllegalStateException("Generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI chat failed", e)
            Result.failure(e)
        }
    }

    suspend fun simplePrompt(
        systemPrompt: String?,
        userPrompt: String,
        fastMode: Boolean = false,
        maxOutputTokens: Int? = null
    ): Result<String> {
        val streamBlock: suspend (GenerativeModel) -> String = { model ->
            val buffer = StringBuilder()
            model.generateContentStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString().trim()
        }

        return try {
            val reply = if (fastMode) {
                val fastModel = resolveFastModel(systemPrompt, maxOutputTokens)
                withTimeout(FAST_TIMEOUT_MS) { streamBlock(fastModel) }
            } else {
                val (primary, fallback) = resolveModels(systemPrompt, maxOutputTokens)
                runWithFallback(primary, fallback, streamBlock)
            }
            if (reply.isNotBlank()) Result.success(reply)
            else Result.failure(IllegalStateException("Gemini returned an empty response."))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase AI prompt timed out", e)
            Result.failure(IllegalStateException("Generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI prompt failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeVision(
        bitmap: Bitmap?,
        userPrompt: String,
        systemPrompt: String? = null,
        maxOutputTokens: Int = 768
    ): Result<String> {
        val scaled = bitmap?.let { downscaleForVision(it, maxDim = 1024) }
        val payload = content {
            if (scaled != null) {
                image(scaled)
            }
            text(userPrompt)
        }
        val (primary, fallback) = resolveModels(systemPrompt, maxOutputTokens)
        return try {
            val reply = runWithFallback(primary, fallback) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(payload).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString().trim()
            }
            if (reply.isNotBlank()) Result.success(reply)
            else Result.failure(IllegalStateException("Gemini vision returned an empty response."))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase AI vision timed out", e)
            Result.failure(IllegalStateException("Vision analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI vision failed", e)
            Result.failure(e)
        }
    }

    private fun downscaleForVision(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).coerceAtLeast(1)
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return src.scale(newW, newH)
    }
}
