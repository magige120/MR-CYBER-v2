package com.privateagent.private_agent.services

import android.Manifest
import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import com.privateagent.private_agent.data.model.AssistantLanguage
import com.privateagent.private_agent.data.model.ChargingTelemetry
import com.privateagent.private_agent.data.model.VoicePreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.sqrt

private val MARKDOWN_STRIP_REGEX = Regex("[*_`#>]")
private val URL_STRIP_REGEX = Regex("https?://\\S+")
private val EMOJI_STRIP_REGEX = Regex("[\\p{So}\\p{Cn}]+")
private val WHITESPACE_REGEX = Regex("\\s+")

class NativeHardwareController(private val context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var currentVoicePreset: VoicePreset = VoicePreset.RYAN_UK
    private var currentRate: Float = 1.0f
    private var currentPitch: Float = 0.96f
    private var currentLanguage: AssistantLanguage = AssistantLanguage.AUTO
    private var neuralSwahiliEnabled: Boolean = true
    private var activeTtsLangTag: String? = null
    private var lastAppliedVoiceKey: Triple<VoicePreset, Float, Float>? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var isFlashOn = false

    private val _swahiliVoiceAvailable = MutableStateFlow(false)
    val swahiliVoiceAvailable: StateFlow<Boolean> = _swahiliVoiceAvailable.asStateFlow()

    private val _activeSpeechEngine = MutableStateFlow("Gemini HD (Auto)")
    val activeSpeechEngine: StateFlow<String> = _activeSpeechEngine.asStateFlow()

    private val geminiTts = GeminiTtsPlayer(
        onSpeakingChanged = { speaking ->
            _isSpeaking.value = speaking
        },
        onEngineUsed = { label ->
            _activeSpeechEngine.value = label
        }
    )

    private var airGesturesActive = false
    private var sentryActive = false
    private var lastNearTs = 0L
    private var lastWaveTs = 0L
    private var nearStartTs = 0L
    private var lastSentryTriggerTs = 0L

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _soundLevel = MutableStateFlow(0f)
    val soundLevel: StateFlow<Float> = _soundLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _lastAirGesture = MutableStateFlow<String?>(null)
    val lastAirGesture: StateFlow<String?> = _lastAirGesture.asStateFlow()

    private val _chargingTelemetry = MutableStateFlow(readBatteryTelemetry())
    val chargingTelemetry: StateFlow<ChargingTelemetry> = _chargingTelemetry.asStateFlow()

    private val _sentryAlertCount = MutableStateFlow(0)
    val sentryAlertCount: StateFlow<Int> = _sentryAlertCount.asStateFlow()

    var onSpeechFinal: ((String) -> Unit)? = null
    var onSpeechError: ((Int) -> Unit)? = null
    var onAirGesture: ((String) -> Unit)? = null
    var onSentryMotion: ((Float) -> Unit)? = null
    var onChargingConnected: ((ChargingTelemetry) -> Unit)? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val prevCharging = _chargingTelemetry.value.isCharging
            val next = readBatteryTelemetry()
            _chargingTelemetry.value = next
            if (intent?.action == Intent.ACTION_POWER_CONNECTED || (!prevCharging && next.isCharging)) {
                onChargingConnected?.invoke(next)
            }
        }
    }

    init {
        initTts()
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            }
            ContextCompat.registerReceiver(
                context,
                batteryReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
                refreshSwahiliVoiceAvailability()
                applyVoicePreset(currentVoicePreset, currentRate, currentPitch)
            }
        }
    }

    private fun refreshSwahiliVoiceAvailability() {
        val engine = tts ?: return
        val swKe = engine.isLanguageAvailable(Locale.forLanguageTag("sw-KE"))
        val swTz = engine.isLanguageAvailable(Locale.forLanguageTag("sw-TZ"))
        val swAny = engine.isLanguageAvailable(Locale.forLanguageTag("sw"))
        val available = listOf(swKe, swTz, swAny).any {
            it >= TextToSpeech.LANG_AVAILABLE
        }
        _swahiliVoiceAvailable.value = available
    }

    fun setAssistantLanguage(language: AssistantLanguage) {
        currentLanguage = language
        if (ttsReady) {
            activeTtsLangTag = null
            if (language == AssistantLanguage.SWAHILI) {
                applyLocaleForSpeech(isSwahili = true)
            } else {
                applyLocaleForSpeech(isSwahili = false)
            }
        }
    }

    fun setNeuralSwahiliVoice(enabled: Boolean) {
        neuralSwahiliEnabled = enabled
        _activeSpeechEngine.value = if (enabled) {
            "Gemini HD (Swahili)"
        } else {
            if (_swahiliVoiceAvailable.value) "Device TTS (Swahili)" else "Device TTS (No SW Pack)"
        }
    }

    fun applyVoicePreset(preset: VoicePreset, rate: Float, pitch: Float) {
        currentVoicePreset = preset
        currentRate = rate.coerceIn(0.6f, 1.6f)
        currentPitch = pitch.coerceIn(0.6f, 1.4f)
        if (!ttsReady) return
        val key = Triple(preset, currentRate, currentPitch)
        if (key == lastAppliedVoiceKey) return
        lastAppliedVoiceKey = key
        activeTtsLangTag = null
        val isSwPreset = preset.languageTag.startsWith("sw")
        applyLocaleForSpeech(isSwahili = isSwPreset || currentLanguage == AssistantLanguage.SWAHILI)
    }

    private fun applyLocaleForSpeech(isSwahili: Boolean) {
        val engine = tts ?: return
        val targetTag = when {
            isSwahili && currentVoicePreset.languageTag.startsWith("sw") -> currentVoicePreset.languageTag
            isSwahili -> "sw-KE"
            else -> currentVoicePreset.languageTag.takeUnless { it.startsWith("sw") } ?: "en-GB"
        }
        if (activeTtsLangTag == targetTag) return

        val desiredLocale = if (isSwahili) {
            listOf(targetTag, "sw-KE", "sw-TZ", "sw")
                .map { Locale.forLanguageTag(it) }
                .firstOrNull { engine.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }
                ?: Locale.forLanguageTag(targetTag)
        } else {
            Locale.forLanguageTag(targetTag)
        }

        val langRes = engine.setLanguage(desiredLocale)
        // Slightly steadier rate for Swahili makes syllables crisper and easier to understand
        val effectiveRate = if (isSwahili) (currentRate * 0.94f).coerceIn(0.6f, 1.4f) else currentRate
        engine.setSpeechRate(effectiveRate)
        engine.setPitch(currentPitch)

        if (langRes >= TextToSpeech.LANG_AVAILABLE) {
            val voices = engine.voices.orEmpty()
            val countryMatch = voices.filter {
                it.locale.language.equals(desiredLocale.language, ignoreCase = true) &&
                    it.locale.country.equals(desiredLocale.country, ignoreCase = true)
            }
            val langMatch = countryMatch.ifEmpty {
                voices.filter { it.locale.language.equals(desiredLocale.language, ignoreCase = true) }
            }
            val desiredMale = currentVoicePreset == VoicePreset.RYAN_UK ||
                currentVoicePreset == VoicePreset.GUY_US ||
                currentVoicePreset == VoicePreset.SWAHILI_KE ||
                currentVoicePreset == VoicePreset.SWAHILI_TZ
            val preferred = langMatch.sortedByDescending { v ->
                var score = 0
                if (!v.isNetworkConnectionRequired) score += 2
                if (v.quality >= 400) score += 4
                val n = v.name.lowercase()
                if (desiredMale && (n.contains("male") || n.contains("rjs") || n.contains("gbd") || n.contains("swm") || n.contains("network"))) score += 1
                if (!desiredMale && (n.contains("female") || n.contains("gbc") || n.contains("ie") || n.contains("swf"))) score += 1
                score
            }.firstOrNull()
            if (preferred != null) {
                engine.voice = preferred
            }
            activeTtsLangTag = targetTag
        } else {
            // Do not cache failed locale tags so fallback retries cleanly when voice packs are installed
            activeTtsLangTag = null
        }
    }

    private fun cleanForSpeech(text: String, isSwahili: Boolean): String {
        var cleaned = text
            .replace(URL_STRIP_REGEX, "")
            .replace(MARKDOWN_STRIP_REGEX, "")
            .replace(EMOJI_STRIP_REGEX, "")
        if (isSwahili) {
            cleaned = normalizeSwahiliForSpeech(cleaned)
        }
        return cleaned.replace(WHITESPACE_REGEX, " ").trim()
    }

    private fun speakDeviceTts(clean: String, isSwahili: Boolean, flushFirst: Boolean) {
        if (!ttsReady || clean.isEmpty()) return
        applyLocaleForSpeech(isSwahili)
        _activeSpeechEngine.value = if (isSwahili) {
            if (_swahiliVoiceAvailable.value) "Device TTS (Swahili)" else "Device TTS (Install SW Pack)"
        } else {
            "Device TTS (${currentVoicePreset.languageTag})"
        }
        val mode = if (flushFirst) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(clean, mode, Bundle(), UUID.randomUUID().toString())
    }

    fun speak(text: String, languageHintSwahili: Boolean? = null) {
        if (text.isBlank()) return
        val isSw = languageHintSwahili ?: (currentLanguage == AssistantLanguage.SWAHILI ||
            (currentLanguage != AssistantLanguage.ENGLISH && looksLikeSwahili(text)))
        val clean = cleanForSpeech(text, isSw)
        if (clean.isEmpty()) return
        if (isSw && neuralSwahiliEnabled) {
            tts?.stop()
            geminiTts.enqueue(
                text = clean,
                preset = currentVoicePreset,
                isSwahili = true,
                speechRate = currentRate,
                flushFirst = true,
                onFallback = { speakDeviceTts(clean, isSwahili = true, flushFirst = true) }
            )
        } else {
            geminiTts.stop()
            speakDeviceTts(clean, isSw, flushFirst = true)
        }
    }

    fun speakQueued(text: String, flushFirst: Boolean, languageHintSwahili: Boolean? = null) {
        if (text.isBlank()) return
        val isSw = languageHintSwahili ?: (currentLanguage == AssistantLanguage.SWAHILI ||
            (currentLanguage != AssistantLanguage.ENGLISH && looksLikeSwahili(text)))
        val clean = cleanForSpeech(text, isSw)
        if (clean.isEmpty()) return
        if (isSw && neuralSwahiliEnabled) {
            if (flushFirst) tts?.stop()
            geminiTts.enqueue(
                text = clean,
                preset = currentVoicePreset,
                isSwahili = true,
                speechRate = currentRate,
                flushFirst = flushFirst,
                onFallback = { speakDeviceTts(clean, isSwahili = true, flushFirst = false) }
            )
        } else {
            if (flushFirst) geminiTts.stop()
            speakDeviceTts(clean, isSw, flushFirst = flushFirst)
        }
    }

    fun openTtsSettings() {
        runCatching {
            val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun stopSpeaking() {
        geminiTts.stop()
        tts?.stop()
        _isSpeaking.value = false
    }

    fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun startListening() {
        if (!hasAudioPermission()) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return
        if (_isSpeaking.value) stopSpeaking()
        if (speechRecognizer != null) stopListening()

        // Explicitly use standard createSpeechRecognizer (avoids OEM createOnDeviceSpeechRecognizer bug)
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
                _partialTranscript.value = ""
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                _soundLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _soundLevel.value = 0f
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _soundLevel.value = 0f
                onSpeechError?.invoke(error)
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _soundLevel.value = 0f
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                _partialTranscript.value = text
                if (text.isNotBlank()) {
                    onSpeechFinal?.invoke(text)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                if (text.isNotBlank()) {
                    _partialTranscript.value = text
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val sttLangTag = when (currentLanguage) {
            AssistantLanguage.SWAHILI -> if (currentVoicePreset.languageTag.startsWith("sw")) currentVoicePreset.languageTag else "sw-KE"
            AssistantLanguage.ENGLISH -> if (currentVoicePreset.languageTag.startsWith("sw")) "en-GB" else currentVoicePreset.languageTag
            AssistantLanguage.AUTO -> if (currentVoicePreset.languageTag.startsWith("sw")) currentVoicePreset.languageTag else null
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            if (sttLangTag != null) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, sttLangTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, sttLangTag)
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            }
            // Shorten silence wait so commands finalize promptly after the user stops speaking
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 400L)
        }
        runCatching { recognizer.startListening(intent) }
    }

    fun stopListening() {
        val current = speechRecognizer ?: run {
            _isListening.value = false
            _soundLevel.value = 0f
            return
        }
        speechRecognizer = null
        runCatching {
            current.stopListening()
            current.cancel()
            current.destroy()
        }
        _isListening.value = false
        _soundLevel.value = 0f
    }

    fun setAirGesturesEnabled(enabled: Boolean) {
        airGesturesActive = enabled
        val prox = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY) ?: return
        if (enabled) {
            sensorManager.registerListener(this, prox, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager.unregisterListener(this, prox)
        }
    }

    fun setSentryModeEnabled(enabled: Boolean) {
        sentryActive = enabled
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        if (enabled) {
            sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_NORMAL)
        } else {
            sensorManager.unregisterListener(this, accel)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        val now = System.currentTimeMillis()
        when (event.sensor.type) {
            Sensor.TYPE_PROXIMITY -> if (airGesturesActive) {
                val dist = event.values.firstOrNull() ?: 10f
                val maxRange = event.sensor.maximumRange.coerceAtLeast(1f)
                val isNear = dist < (maxRange * 0.5f).coerceAtMost(4f)
                if (isNear && nearStartTs == 0L) {
                    nearStartTs = now
                    lastNearTs = now
                } else if (!isNear && nearStartTs > 0L) {
                    val duration = now - nearStartTs
                    nearStartTs = 0L
                    val gesture = when {
                        duration >= 700L -> "palm_hover"
                        now - lastWaveTs in 120L..900L -> "double_wave"
                        else -> "wave"
                    }
                    lastWaveTs = now
                    _lastAirGesture.value = gesture
                    hapticTick()
                    onAirGesture?.invoke(gesture)
                }
            }
            Sensor.TYPE_ACCELEROMETER -> if (sentryActive) {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val magnitude = sqrt(x * x + y * y + z * z)
                val delta = kotlin.math.abs(magnitude - SensorManager.GRAVITY_EARTH)
                if (delta > 3.6f && now - lastSentryTriggerTs > 5000L) {
                    lastSentryTriggerTs = now
                    _sentryAlertCount.value += 1
                    hapticTick()
                    onSentryMotion?.invoke(delta)
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    fun toggleTorch(enable: Boolean? = null): Boolean {
        return runCatching {
            val id = cameraManager?.cameraIdList?.firstOrNull() ?: return false
            val target = enable ?: !isFlashOn
            cameraManager.setTorchMode(id, target)
            isFlashOn = target
            target
        }.getOrDefault(isFlashOn)
    }

    fun isTorchOn(): Boolean = isFlashOn

    fun setMediaVolumePercent(percent: Int): Int {
        val am = audioManager ?: return 0
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = ((percent.coerceIn(0, 100) / 100f) * max).toInt()
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        return (target * 100f / max.coerceAtLeast(1)).toInt()
    }

    fun getMediaVolumePercent(): Int {
        val am = audioManager ?: return 0
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((cur * 100f) / max).toInt()
    }

    fun setAlarm(hour: Int, minute: Int, label: String): Boolean {
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchAppByName(name: String): Boolean {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
        val match = apps.firstOrNull {
            it.loadLabel(pm).toString().contains(name, ignoreCase = true) ||
                it.activityInfo.packageName.contains(name, ignoreCase = true)
        } ?: return false
        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return true
    }

    fun readBatteryTelemetry(): ChargingTelemetry {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val source = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Fast Charge"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless Coil"
            else -> "Battery"
        }
        val tempC = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val voltageMv = i?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val currentUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
        val watts = if (charging && voltageMv > 0 && currentUa != 0) {
            kotlin.math.abs((voltageMv / 1000f) * (currentUa / 1_000_000f))
        } else if (charging) {
            if (source.contains("AC")) 18.0f else if (source.contains("Wireless")) 12.0f else 5.0f
        } else 0f
        val health = when (i?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Nominal"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Good"
        }
        return ChargingTelemetry(
            isCharging = charging,
            batteryPercent = pct,
            temperatureC = tempC,
            voltageMv = voltageMv,
            powerSource = source,
            health = health,
            wattageEstimate = watts
        )
    }

    fun getDiagnosticsSummary(): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / (1024f * 1024f * 1024f)
        val freeRamGb = memInfo.availMem / (1024f * 1024f * 1024f)

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeStorageGb = stat.availableBytes / (1024f * 1024f * 1024f)
        val totalStorageGb = stat.totalBytes / (1024f * 1024f * 1024f)
        val battery = readBatteryTelemetry()
        val vol = getMediaVolumePercent()
        val a11y = AgentAccessibilityService.isConnected.value
        val notif = InboxNotificationListenerService.isConnected.value

        return buildString {
            appendLine("Battery: ${battery.batteryPercent}% (${battery.powerSource}, ${"%.1f".format(battery.temperatureC)}°C, ${battery.health})")
            appendLine("RAM: ${"%.1f".format(freeRamGb)} GB free / ${"%.1f".format(totalRamGb)} GB total")
            appendLine("Storage: ${"%.1f".format(freeStorageGb)} GB free / ${"%.1f".format(totalStorageGb)} GB total")
            appendLine("Media Volume: $vol% | Torch: ${if (isFlashOn) "ON" else "OFF"}")
            appendLine("Accessibility: ${if (a11y) "Active" else "Off"} | Inbox Listener: ${if (notif) "Active" else "Off"}")
        }.trim()
    }

    fun getTopUsedAppsSummary(): String {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return "Usage stats unavailable."
        val end = System.currentTimeMillis()
        val start = end - 24L * 60L * 60L * 1000L
        val stats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
        }.getOrDefault(emptyList())
        val top = stats
            .filter { it.totalTimeInForeground > 60_000L }
            .sortedByDescending { it.totalTimeInForeground }
            .take(5)
        if (top.isEmpty()) return "Grant Usage Access in Settings to view screen time breakdown."
        val pm = context.packageManager
        return top.joinToString("\n") { s ->
            val label = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(s.packageName, 0)).toString()
            }.getOrDefault(s.packageName.substringAfterLast('.'))
            val mins = s.totalTimeInForeground / 60_000L
            "• $label — ${mins}m"
        }
    }

    fun saveNoteToAppStorage(fileName: String, content: String): String {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "jarvis_note.txt" }
        val dir = File(context.filesDir, "notes").apply { mkdirs() }
        val file = File(dir, safeName)
        file.writeText(content)
        return file.absolutePath
    }

    fun isBatteryOptimizationIgnored(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun hapticTick() {
        runCatching {
            val vib = if (android.os.Build.VERSION.SDK_INT >= 31) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vib?.vibrate(VibrationEffect.createOneShot(32L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun getDiagnosticsSummarySwahili(): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / (1024f * 1024f * 1024f)
        val freeRamGb = memInfo.availMem / (1024f * 1024f * 1024f)
        val stat = StatFs(Environment.getDataDirectory().path)
        val freeStorageGb = stat.availableBytes / (1024f * 1024f * 1024f)
        val battery = readBatteryTelemetry()
        val vol = getMediaVolumePercent()
        val torchText = if (isFlashOn) "imewashwa" else "imezimwa"
        val powerText = when (battery.powerSource) {
            "AC Fast Charge" -> "chaji ya haraka"
            "USB" -> "kebo ya USB"
            "Wireless Coil" -> "chaji isiyo na waya"
            else -> "betri"
        }
        return "Hali ya simu iko vizuri. Betri ipo asilimia ${battery.batteryPercent} kupitia $powerText, " +
            "na joto ni nyuzi ${"%.1f".format(battery.temperatureC)}. " +
            "Kumbukumbu ya RAM iliyobaki ni gigabaiti ${"%.1f".format(freeRamGb)} kati ya ${"%.1f".format(totalRamGb)}, " +
            "na nafasi ya kuhifadhi iliyobaki ni gigabaiti ${"%.1f".format(freeStorageGb)}. " +
            "Sauti ipo asilimia $vol, na tochi $torchText."
    }

    fun release() {
        stopListening()
        geminiTts.release()
        runCatching { context.unregisterReceiver(batteryReceiver) }
        sensorManager?.unregisterListener(this)
        tts?.shutdown()
    }
}
