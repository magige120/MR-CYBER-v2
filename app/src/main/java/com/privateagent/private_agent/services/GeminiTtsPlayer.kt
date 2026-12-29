package com.privateagent.private_agent.services

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import com.privateagent.private_agent.data.model.VoicePreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

private const val TTS_TAG = "GeminiTtsPlayer"
private const val GEMINI_TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val DEFAULT_SAMPLE_RATE = 24_000
private const val TTS_TIMEOUT_MS = 18_000L

private data class TtsRequest(
    val id: Int,
    val text: String,
    val voiceName: String,
    val languageCode: String,
    val speechRate: Float,
    val onFallback: () -> Unit
)

/**
 * Generates and plays natural, native-accented spoken audio (especially clear Kiswahili Sanifu)
 * using Gemini TTS via Firebase AI Logic (`gemini-3.1-flash-tts-preview`), with automatic fallback
 * to on-device Android TTS whenever offline, rate-limited, or unavailable.
 */
class GeminiTtsPlayer(
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onEngineUsed: (String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<TtsRequest>(Channel.UNLIMITED)
    private val modelCache = ConcurrentHashMap<Pair<String, String>, GenerativeModel>()
    private val generationCounter = AtomicInteger(0)

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var currentPlaybackJob: Job? = null

    @Volatile
    private var released = false

    init {
        scope.launch {
            for (req in queue) {
                if (released) break
                if (req.id != generationCounter.get()) continue
                playRequest(req)
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateModel(voiceName: String, languageCode: String): GenerativeModel {
        val key = voiceName to languageCode
        modelCache[key]?.let { return it }
        val model = Firebase.ai.generativeModel(
            modelName = GEMINI_TTS_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = Voice(voiceName),
                    languageCode = languageCode
                )
            }
        )
        return modelCache.putIfAbsent(key, model) ?: model
    }

    fun pickVoiceName(preset: VoicePreset, isSwahili: Boolean): String = when (preset) {
        VoicePreset.SWAHILI_KE -> "Orus"   // Warm, clear masculine cadence
        VoicePreset.SWAHILI_TZ -> "Charon" // Calm, composed coastal Swahili tone
        VoicePreset.EMILY_IE,
        VoicePreset.LIBBY_UK -> "Aoede"
        VoicePreset.GUY_US -> "Puck"
        VoicePreset.RYAN_UK -> if (isSwahili) "Orus" else "Charon"
    }

    fun enqueue(
        text: String,
        preset: VoicePreset,
        isSwahili: Boolean,
        speechRate: Float,
        flushFirst: Boolean,
        onFallback: () -> Unit
    ) {
        if (released || text.isBlank()) return
        val genId = if (flushFirst) {
            stopInternal()
            generationCounter.incrementAndGet()
        } else {
            generationCounter.get()
        }
        val langCode = when {
            isSwahili && preset == VoicePreset.SWAHILI_TZ -> "sw-TZ"
            isSwahili -> "sw-KE"
            else -> preset.languageTag
        }
        val voice = pickVoiceName(preset, isSwahili)
        queue.trySend(
            TtsRequest(
                id = genId,
                text = text,
                voiceName = voice,
                languageCode = langCode,
                speechRate = speechRate.coerceIn(0.75f, 1.35f),
                onFallback = onFallback
            )
        )
    }

    fun stop() {
        generationCounter.incrementAndGet()
        stopInternal()
    }

    private fun stopInternal() {
        currentPlaybackJob?.cancel()
        currentPlaybackJob = null
        val track = activeTrack
        activeTrack = null
        if (track != null) {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.release()
            }
        }
        onSpeakingChanged(false)
    }

    private suspend fun playRequest(req: TtsRequest) {
        val job = scope.launch {
            var speakingStarted = false
            try {
                val prompt = buildTtsDirective(req.text, req.languageCode)
                val model = getOrCreateModel(req.voiceName, req.languageCode)

                val audioBytes = withTimeout(TTS_TIMEOUT_MS) {
                    val pcmOut = ByteArrayOutputStream()
                    var detectedSampleRate = DEFAULT_SAMPLE_RATE
                    model.generateContentStream(prompt).collect { chunk ->
                        if (req.id != generationCounter.get()) return@collect
                        val parts = chunk.candidates.firstOrNull()?.content?.parts.orEmpty()
                        for (part in parts) {
                            if (part is InlineDataPart) {
                                val mime = part.mimeType.lowercase()
                                parseSampleRateFromMime(mime)?.let { detectedSampleRate = it }
                                if (part.inlineData.isNotEmpty()) {
                                    pcmOut.write(part.inlineData)
                                }
                            }
                        }
                    }
                    Pair(pcmOut.toByteArray(), detectedSampleRate)
                }

                if (req.id != generationCounter.get() || !isActive) return@launch

                val (rawBytes, mimeRate) = audioBytes
                if (rawBytes.size < 64) {
                    Log.w(TTS_TAG, "Gemini TTS returned empty/tiny audio; falling back to device TTS")
                    req.onFallback()
                    return@launch
                }

                val parsed = stripWavHeaderIfPresent(rawBytes, mimeRate)
                if (parsed.pcmBytes.isEmpty()) {
                    req.onFallback()
                    return@launch
                }

                onEngineUsed("Gemini HD (${req.languageCode})")
                onSpeakingChanged(true)
                speakingStarted = true
                playPcm(parsed.pcmBytes, parsed.sampleRate, req.speechRate, req.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TTS_TAG, "Gemini TTS unavailable (${e.javaClass.simpleName}: ${e.message}); falling back", e)
                if (req.id == generationCounter.get()) {
                    req.onFallback()
                }
            } finally {
                if (speakingStarted && req.id == generationCounter.get()) {
                    onSpeakingChanged(false)
                }
            }
        }
        currentPlaybackJob = job
        job.join()
    }

    private fun buildTtsDirective(text: String, languageCode: String): String {
        return if (languageCode.startsWith("sw")) {
            val dialect = if (languageCode.equals("sw-TZ", ignoreCase = true)) {
                "Tanzanian coastal standard Swahili (Kiswahili Sanifu cha Tanzania)"
            } else {
                "East African standard Swahili (Kiswahili Sanifu)"
            }
            "Read the following text aloud naturally in warm, crystal-clear $dialect. " +
                "Pronounce every vowel cleanly (a, e, i, o, u), keep natural syllable rhythm and stress on the second-to-last syllable, " +
                "and pause smoothly at commas and periods. Do NOT add extra commentary or translate.\n\n$text"
        } else {
            "Read the following text aloud naturally, clearly, and calmly without adding extra commentary:\n\n$text"
        }
    }

    private fun playPcm(pcmBytes: ByteArray, sampleRate: Int, rate: Float, genId: Int) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activeTrack = track
        try {
            if (rate !in 0.96f..1.04f) {
                runCatching {
                    val params = track.playbackParams.apply { speed = rate }
                    track.playbackParams = params
                }
            }
            track.play()
            var offset = 0
            val chunkSize = minBuf
            while (offset < pcmBytes.size && genId == generationCounter.get()) {
                val len = minOf(chunkSize, pcmBytes.size - offset)
                val written = track.write(pcmBytes, offset, len)
                if (written <= 0) break
                offset += written
            }
            // Wait briefly for buffered tail to finish cleanly
            if (genId == generationCounter.get()) {
                val tailMs = ((minBuf.toLong() * 1000L) / (sampleRate * 2L)).coerceIn(80L, 450L)
                Thread.sleep(tailMs)
            }
        } catch (_: InterruptedException) {
            // Cancelled cleanly
        } finally {
            if (activeTrack === track) activeTrack = null
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    private fun parseSampleRateFromMime(mime: String): Int? {
        val match = Regex("rate=(\\d{4,6})").find(mime) ?: return null
        return match.groupValues.getOrNull(1)?.toIntOrNull()
    }

    private data class ParsedPcm(val pcmBytes: ByteArray, val sampleRate: Int)

    private fun stripWavHeaderIfPresent(bytes: ByteArray, fallbackRate: Int): ParsedPcm {
        if (bytes.size > 44 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() &&
            bytes[11] == 'E'.code.toByte()
        ) {
            val sr = ((bytes[24].toInt() and 0xFF)) or
                ((bytes[25].toInt() and 0xFF) shl 8) or
                ((bytes[26].toInt() and 0xFF) shl 16) or
                ((bytes[27].toInt() and 0xFF) shl 24)
            val dataStart = findDataChunkOffset(bytes)
            val validRate = if (sr in 8_000..48_000) sr else fallbackRate
            return ParsedPcm(bytes.copyOfRange(dataStart, bytes.size), validRate)
        }
        return ParsedPcm(bytes, fallbackRate)
    }

    private fun findDataChunkOffset(bytes: ByteArray): Int {
        var i = 12
        while (i + 8 <= bytes.size) {
            val isData = bytes[i] == 'd'.code.toByte() &&
                bytes[i + 1] == 'a'.code.toByte() &&
                bytes[i + 2] == 't'.code.toByte() &&
                bytes[i + 3] == 'a'.code.toByte()
            if (isData) return (i + 8).coerceAtMost(bytes.size)
            val chunkSize = ((bytes[i + 4].toInt() and 0xFF)) or
                ((bytes[i + 5].toInt() and 0xFF) shl 8) or
                ((bytes[i + 6].toInt() and 0xFF) shl 16) or
                ((bytes[i + 7].toInt() and 0xFF) shl 24)
            if (chunkSize < 0) break
            i += 8 + chunkSize
        }
        return 44.coerceAtMost(bytes.size)
    }

    fun release() {
        released = true
        stop()
        queue.close()
    }
}
