package com.privateagent.private_agent.services

import android.app.Application
import android.graphics.Bitmap
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.privateagent.private_agent.data.model.AppMode
import com.privateagent.private_agent.data.model.AssistantLanguage
import com.privateagent.private_agent.data.model.CalendarItem
import com.privateagent.private_agent.data.model.ChatMessage
import com.privateagent.private_agent.data.model.ChatRole
import com.privateagent.private_agent.data.model.DecoupledTask
import com.privateagent.private_agent.data.model.DetectedEmotion
import com.privateagent.private_agent.data.model.JarvisScreenStyle
import com.privateagent.private_agent.data.model.JarvisVisualState
import com.privateagent.private_agent.data.model.JarvisWorkflow
import com.privateagent.private_agent.data.model.MemoryFact
import com.privateagent.private_agent.data.model.NetworkAuditReport
import com.privateagent.private_agent.data.model.NoteEntry
import com.privateagent.private_agent.data.model.OpticalSolveMode
import com.privateagent.private_agent.data.model.OpticalSolveResult
import com.privateagent.private_agent.data.model.PolyglotMessage
import com.privateagent.private_agent.data.model.ProactiveSuggestion
import com.privateagent.private_agent.data.model.Skill
import com.privateagent.private_agent.data.model.TaskHistoryEntry
import com.privateagent.private_agent.data.model.TaskStatus
import com.privateagent.private_agent.data.model.TaskStep
import com.privateagent.private_agent.data.model.TodoItem
import com.privateagent.private_agent.data.model.VisionMode
import com.privateagent.private_agent.data.store.AppSettings
import com.privateagent.private_agent.data.store.LocalDataRepositories
import com.privateagent.private_agent.data.store.SettingsRepository
import com.privateagent.private_agent.firebase.FirebaseAiService
import com.privateagent.private_agent.firebase.JarvisFirestoreRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Calendar

private const val VM_TAG = "JarvisViewModel"
private const val STREAM_UI_THROTTLE_MS = 45L
private val DIGIT_REGEX = Regex("\\d+")
private val SPLIT_TASK_REGEX = Regex("\\b(and then|and|then|,)\\b", RegexOption.IGNORE_CASE)
private val SENTENCE_BOUNDARY_REGEX = Regex("[.!?\\n](?=\\s|$)")

class JarvisViewModel(
    app: Application,
    private val userId: String,
    private val firestoreRepo: JarvisFirestoreRepository
) : ViewModel() {

    val settingsRepo = SettingsRepository(app)
    val dataRepo = LocalDataRepositories(app)
    val hardware = NativeHardwareController(app)
    private val aiClient = AiClient()
    private val firebaseAi = FirebaseAiService()
    private val radarService = AirspaceRadarService(aiClient.getHttpClient())
    private val networkAuditService = NetworkAuditService(app)

    val settings: StateFlow<AppSettings> = settingsRepo.settings
    val isAccessibilityConnected = AgentAccessibilityService.isConnected
    val isNotificationListenerConnected = InboxNotificationListenerService.isConnected
    val isListening = hardware.isListening
    val isSpeaking = hardware.isSpeaking
    val soundLevel = hardware.soundLevel
    val partialTranscript = hardware.partialTranscript
    val chargingTelemetry = hardware.chargingTelemetry
    val lastAirGesture = hardware.lastAirGesture
    val sentryAlertCount = hardware.sentryAlertCount
    val isBackgroundServiceRunning = JarvisOverlayService.isRunning
    val isFloatingBubbleVisible = JarvisOverlayService.isOverlayVisible
    val swahiliVoiceAvailable = hardware.swahiliVoiceAvailable
    val activeSpeechEngine = hardware.activeSpeechEngine
    private val appContext = app.applicationContext

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    val todos: StateFlow<List<TodoItem>> = firestoreRepo.observeTodos()
        .map { list ->
            list.map {
                TodoItem(
                    id = it.id,
                    title = it.title,
                    notes = it.notes,
                    priority = it.priority.toInt(),
                    done = it.done,
                    createdAtMs = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }.sortedByDescending { it.createdAtMs }
        }
        .catch { err -> handleStreamError(err, "todos") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val calendar: StateFlow<List<CalendarItem>> = firestoreRepo.observeCalendar()
        .map { list ->
            list.map {
                CalendarItem(
                    id = it.id,
                    title = it.title,
                    dateTimeLabel = it.dateTimeLabel,
                    location = it.location,
                    notes = it.notes,
                    timestampMs = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }.sortedByDescending { it.timestampMs }
        }
        .catch { err -> handleStreamError(err, "calendar") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notes: StateFlow<List<NoteEntry>> = firestoreRepo.observeNotes()
        .map { list ->
            list.map {
                NoteEntry(
                    id = it.id,
                    title = it.title,
                    content = it.content,
                    tag = it.tag,
                    updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }.sortedByDescending { it.updatedAtMs }
        }
        .catch { err -> handleStreamError(err, "notes") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val memories: StateFlow<List<MemoryFact>> = firestoreRepo.observeMemories()
        .map { list ->
            list.map {
                MemoryFact(
                    id = it.id,
                    fact = it.fact,
                    category = it.category,
                    createdAtMs = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }.sortedByDescending { it.createdAtMs }
        }
        .catch { err -> handleStreamError(err, "memories") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val history: StateFlow<List<TaskHistoryEntry>> = firestoreRepo.observeHistory()
        .map { list ->
            list.map {
                TaskHistoryEntry(
                    id = it.id,
                    prompt = it.prompt,
                    mode = AppMode.entries.firstOrNull { m -> m.name == it.mode } ?: AppMode.JARVIS,
                    status = TaskStatus.entries.firstOrNull { s -> s.name == it.status } ?: TaskStatus.COMPLETED,
                    startedAtMs = it.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                    stepCount = it.stepCount.toInt(),
                    logs = it.logs
                )
            }.sortedByDescending { it.startedAtMs }
        }
        .catch { err -> handleStreamError(err, "history") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _visualState = MutableStateFlow(JarvisVisualState.IDLE)
    val visualState: StateFlow<JarvisVisualState> = _visualState.asStateFlow()

    private val _activeTaskStatus = MutableStateFlow<String?>(null)
    val activeTaskStatus: StateFlow<String?> = _activeTaskStatus.asStateFlow()

    private val _isTaskRunning = MutableStateFlow(false)
    val isTaskRunning: StateFlow<Boolean> = _isTaskRunning.asStateFlow()

    private val _jarvisCaption = MutableStateFlow("Systems nominal. Tap the core to speak.")
    val jarvisCaption: StateFlow<String> = _jarvisCaption.asStateFlow()

    private val _detectedEmotion = MutableStateFlow(DetectedEmotion.NEUTRAL)
    val detectedEmotion: StateFlow<DetectedEmotion> = _detectedEmotion.asStateFlow()

    private val _decoupledTasks = MutableStateFlow<List<DecoupledTask>>(emptyList())
    val decoupledTasks: StateFlow<List<DecoupledTask>> = _decoupledTasks.asStateFlow()

    private val _codeBlackActive = MutableStateFlow(false)
    val codeBlackActive: StateFlow<Boolean> = _codeBlackActive.asStateFlow()

    private val _showChargingOverlay = MutableStateFlow(false)
    val showChargingOverlay: StateFlow<Boolean> = _showChargingOverlay.asStateFlow()

    private val _showAirGesturesHud = MutableStateFlow(false)
    val showAirGesturesHud: StateFlow<Boolean> = _showAirGesturesHud.asStateFlow()

    private val _proactiveSuggestion = MutableStateFlow<ProactiveSuggestion?>(null)
    val proactiveSuggestion: StateFlow<ProactiveSuggestion?> = _proactiveSuggestion.asStateFlow()

    private val _polyglotMessages = MutableStateFlow<List<PolyglotMessage>>(emptyList())
    val polyglotMessages: StateFlow<List<PolyglotMessage>> = _polyglotMessages.asStateFlow()

    private val _opticalResult = MutableStateFlow<OpticalSolveResult?>(null)
    val opticalResult: StateFlow<OpticalSolveResult?> = _opticalResult.asStateFlow()

    private val _radarState = MutableStateFlow<AirspaceRadarService.AirspaceScanResult?>(null)
    val radarState: StateFlow<AirspaceRadarService.AirspaceScanResult?> = _radarState.asStateFlow()

    private val _networkAudit = MutableStateFlow<NetworkAuditReport?>(null)
    val networkAudit: StateFlow<NetworkAuditReport?> = _networkAudit.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _cameraVisionResult = MutableStateFlow<String?>(null)
    val cameraVisionResult: StateFlow<String?> = _cameraVisionResult.asStateFlow()

    private val _cameraVisionLoading = MutableStateFlow(false)
    val cameraVisionLoading: StateFlow<Boolean> = _cameraVisionLoading.asStateFlow()

    private val _lastCameraGestureLabel = MutableStateFlow<String?>(null)
    val lastCameraGestureLabel: StateFlow<String?> = _lastCameraGestureLabel.asStateFlow()

    private var activeJob: Job? = null
    private var alwaysOnRearmJob: Job? = null
    private var appInForeground = false
    private var wasSpeaking = false
    private var wasTaskRunning = false
    private var lastSpokenReply = ""

    init {
        hardware.onSpeechFinal = { text ->
            if (_codeBlackActive.value) {
                val lower = text.lowercase()
                val phrase = settings.value.codeBlackPinPhrase.lowercase()
                if (lower.contains(phrase) || lower.contains("stand down jarvis") ||
                    lower.contains("override alpha") || lower.contains("abuzar protocol") ||
                    lower.contains("disarm")
                ) {
                    disarmCodeBlack()
                }
            } else {
                submitPrompt(text, speakReply = settings.value.activeMode == AppMode.JARVIS)
                // If local/workflow reply didn't trigger TTS or an async task, re-arm shortly
                if (settings.value.alwaysOnListening && !_isTaskRunning.value && !hardware.isSpeaking.value) {
                    scheduleAlwaysOnRearm(900L)
                }
            }
        }
        hardware.onSpeechError = { errorCode ->
            if (settings.value.alwaysOnListening && appInForeground && !_codeBlackActive.value) {
                when (errorCode) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        settingsRepo.update { it.copy(alwaysOnListening = false) }
                        setStatusBanner("Grant Microphone permission to enable Always-On Listening.")
                    }
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> scheduleAlwaysOnRearm(250L)
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> scheduleAlwaysOnRearm(1000L)
                    else -> scheduleAlwaysOnRearm(1200L)
                }
            }
        }
        hardware.onAirGesture = { gesture ->
            when (gesture) {
                "wave" -> if (isListening.value) hardware.stopListening() else hardware.startListening()
                "double_wave" -> {
                    hardware.stopSpeaking()
                    setStatusBanner("Air Gesture: Double wave — audio silenced.")
                }
                "palm_hover" -> _showAirGesturesHud.value = true
            }
        }
        hardware.onSentryMotion = { delta ->
            setStatusBanner("Sentry Alert: Motion impulse (${"%.1f".format(delta)} m/s²) detected.")
            if (settings.value.sentryModeEnabled) triggerCodeBlack()
        }
        hardware.onChargingConnected = { telemetry ->
            _showChargingOverlay.value = true
            if (settings.value.proactiveVoiceEnabled) {
                val isSw = settings.value.assistantLanguage == AssistantLanguage.SWAHILI ||
                    settings.value.voicePreset.languageTag.startsWith("sw")
                if (isSw) {
                    val src = when (telemetry.powerSource) {
                        "AC Fast Charge" -> "chaji ya haraka ya umeme"
                        "USB" -> "kebo ya USB"
                        "Wireless Coil" -> "chaji isiyo na waya"
                        else -> "chaji"
                    }
                    hardware.speak(
                        "Chaji imeunganishwa. Betri ipo asilimia ${telemetry.batteryPercent} kupitia $src.",
                        languageHintSwahili = true
                    )
                } else {
                    hardware.speak("Power link established at ${telemetry.batteryPercent} percent via ${telemetry.powerSource}.")
                }
            }
        }

        viewModelScope.launch {
            hardware.isListening.collect { listening ->
                if (listening) _visualState.value = JarvisVisualState.LISTENING
                else if (_visualState.value == JarvisVisualState.LISTENING) _visualState.value = JarvisVisualState.IDLE
            }
        }
        viewModelScope.launch {
            hardware.isSpeaking.collect { speaking ->
                if (speaking) {
                    alwaysOnRearmJob?.cancel()
                    _visualState.value = JarvisVisualState.SPEAKING
                } else {
                    if (_visualState.value == JarvisVisualState.SPEAKING) _visualState.value = JarvisVisualState.IDLE
                    if (wasSpeaking && settings.value.alwaysOnListening && !_isTaskRunning.value) {
                        scheduleAlwaysOnRearm(350L)
                    }
                }
                wasSpeaking = speaking
            }
        }
        viewModelScope.launch {
            _isTaskRunning.collect { running ->
                if (running) {
                    alwaysOnRearmJob?.cancel()
                } else if (wasTaskRunning && settings.value.alwaysOnListening && !hardware.isSpeaking.value) {
                    scheduleAlwaysOnRearm(450L)
                }
                wasTaskRunning = running
            }
        }
        viewModelScope.launch {
            settings
                .map { it.alwaysOnListening }
                .distinctUntilChanged()
                .collect { enabled ->
                    if (enabled) {
                        if (appInForeground && hardware.hasAudioPermission()) {
                            scheduleAlwaysOnRearm(150L)
                        }
                    } else {
                        alwaysOnRearmJob?.cancel()
                        hardware.stopListening()
                    }
                }
        }
        viewModelScope.launch {
            settings
                .map { it.assistantLanguage }
                .distinctUntilChanged()
                .collect { lang ->
                    hardware.setAssistantLanguage(lang)
                }
        }
        viewModelScope.launch {
            settings
                .map { it.neuralSwahiliVoice }
                .distinctUntilChanged()
                .collect { enabled ->
                    hardware.setNeuralSwahiliVoice(enabled)
                }
        }
        viewModelScope.launch {
            settings
                .map { Triple(it.voicePreset, it.speechRate, it.speechPitch) }
                .distinctUntilChanged()
                .collect { (preset, rate, pitch) ->
                    hardware.applyVoicePreset(preset, rate, pitch)
                }
        }
        JarvisOverlayService.onSeeScreenRequested = {
            analyzeCurrentScreen(popup = true, speakReply = true)
        }
        JarvisOverlayService.onSpeakPopupRequested = { txt ->
            hardware.speak(txt)
        }
        viewModelScope.launch {
            settings
                .map { it.airGesturesEnabled }
                .distinctUntilChanged()
                .collect { hardware.setAirGesturesEnabled(it) }
        }
        viewModelScope.launch {
            settings
                .map { it.sentryModeEnabled }
                .distinctUntilChanged()
                .collect { hardware.setSentryModeEnabled(it) }
        }
        // Keep persistent background service in sync with user preference
        viewModelScope.launch {
            if (settings.value.floatingCopilotEnabled && !JarvisOverlayService.isRunning.value) {
                runCatching {
                    JarvisOverlayService.start(appContext, showBubble = hardware.canDrawOverlays())
                }
            }
        }
        // Sync Hermes profile from Firestore when available
        viewModelScope.launch {
            firestoreRepo.observeHermesProfile()
                .catch { err -> handleStreamError(err, "profile") }
                .collect { profile ->
                    if (profile != null) {
                        dataRepo.updateHermesDocs(
                            soul = profile.soulMd.ifBlank { dataRepo.soulMd.value },
                            user = profile.userMd.ifBlank { dataRepo.userMd.value },
                            agent = profile.agentMd.ifBlank { dataRepo.agentMd.value }
                        )
                    }
                }
        }
        refreshProactiveSuggestion()
    }

    private fun handleStreamError(error: Throwable, label: String) {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        val msg = fsErr?.localizedMessage ?: error.localizedMessage ?: "Failed to sync $label"
        Log.e(VM_TAG, "Firestore stream error ($label): $msg", error)
        _syncError.value = msg
        _statusBanner.value = "Cloud sync ($label): $msg"
    }

    // Firestore-backed CRUD wrappers
    fun addTodo(title: String, priority: Int = 1) {
        viewModelScope.launch {
            firestoreRepo.addTodo(title, priority = priority).onFailure {
                setStatusBanner("Could not save task: ${it.localizedMessage}")
            }
        }
    }

    fun toggleTodo(id: String) {
        val current = todos.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            firestoreRepo.toggleTodo(id, !current.done).onFailure {
                setStatusBanner("Could not update task: ${it.localizedMessage}")
            }
        }
    }

    fun deleteTodo(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteTodo(id).onFailure {
                setStatusBanner("Could not delete task: ${it.localizedMessage}")
            }
        }
    }

    fun addCalendarEvent(title: String, whenLabel: String) {
        viewModelScope.launch {
            firestoreRepo.addCalendarEvent(title, whenLabel).onFailure {
                setStatusBanner("Could not save event: ${it.localizedMessage}")
            }
        }
    }

    fun deleteCalendarEvent(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteCalendarEvent(id).onFailure {
                setStatusBanner("Could not delete event: ${it.localizedMessage}")
            }
        }
    }

    fun addNote(title: String, content: String, tag: String = "General") {
        viewModelScope.launch {
            firestoreRepo.addNote(title, content, tag).onFailure {
                setStatusBanner("Could not save note: ${it.localizedMessage}")
            }
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteNote(id).onFailure {
                setStatusBanner("Could not delete note: ${it.localizedMessage}")
            }
        }
    }

    fun addMemoryFact(fact: String, category: String = "Preference") {
        viewModelScope.launch {
            firestoreRepo.addMemoryFact(fact, category).onFailure {
                setStatusBanner("Could not save memory: ${it.localizedMessage}")
            }
        }
    }

    fun deleteMemoryFact(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteMemoryFact(id).onFailure {
                setStatusBanner("Could not delete memory: ${it.localizedMessage}")
            }
        }
    }

    fun clearMemories() {
        val current = memories.value
        viewModelScope.launch {
            current.forEach { firestoreRepo.deleteMemoryFact(it.id) }
            setStatusBanner("Cleared cloud memory.")
        }
    }

    fun saveHermesDocs(soul: String, user: String, agent: String) {
        dataRepo.updateHermesDocs(soul, user, agent)
        viewModelScope.launch {
            firestoreRepo.saveHermesProfile(
                soulMd = soul,
                userMd = user,
                agentMd = agent,
                userName = settings.value.userName,
                archetype = settings.value.personalityArchetype.id
            ).onSuccess {
                setStatusBanner("Hermes docs synced to Firestore.")
            }.onFailure {
                setStatusBanner("Saved locally; cloud sync error: ${it.localizedMessage}")
            }
        }
    }

    fun setMode(mode: AppMode) = settingsRepo.update { it.copy(activeMode = mode) }

    fun toggleJarvisStyle() {
        val next = if (settings.value.jarvisScreenStyle == JarvisScreenStyle.ARC_REACTOR) {
            JarvisScreenStyle.HOLOGRAM
        } else JarvisScreenStyle.ARC_REACTOR
        settingsRepo.update { it.copy(jarvisScreenStyle = next) }
    }

    fun toggleVoiceInput() {
        alwaysOnRearmJob?.cancel()
        if (isListening.value) hardware.stopListening() else hardware.startListening()
    }

    fun toggleFloatingCopilot(onRequestOverlayPermission: (() -> Unit)? = null) {
        val enabling = !(settings.value.floatingCopilotEnabled && JarvisOverlayService.isRunning.value)
        settingsRepo.update { it.copy(floatingCopilotEnabled = enabling) }
        if (enabling) {
            val hasOverlay = hardware.canDrawOverlays()
            runCatching { JarvisOverlayService.start(appContext, showBubble = hasOverlay) }
                .onFailure {
                    setStatusBanner("Could not start background service: ${it.localizedMessage}")
                    return
                }
            if (hasOverlay) {
                setStatusBanner("Background & Floating Pop-Up active — drag the bubble anywhere.")
            } else {
                setStatusBanner("Running in background! Allow Display Over Other Apps to show the floating bubble.")
                onRequestOverlayPermission?.invoke()
            }
        } else {
            JarvisOverlayService.stop(appContext)
            setStatusBanner("Background service & floating bubble stopped.")
        }
    }

    fun summonVoiceFromBackground() {
        setMode(AppMode.JARVIS)
        alwaysOnRearmJob?.cancel()
        if (!hardware.hasAudioPermission()) {
            setStatusBanner("Grant Microphone permission to use voice summon.")
            return
        }
        if (hardware.isSpeaking.value) hardware.stopSpeaking()
        hardware.startListening()
        _jarvisCaption.value = "Listening…"
    }

    fun toggleAlwaysOnListening() {
        val next = !settings.value.alwaysOnListening
        if (next && !hardware.hasAudioPermission()) {
            setStatusBanner("Grant Microphone permission to enable Always-On Listening.")
            return
        }
        settingsRepo.update { it.copy(alwaysOnListening = next) }
        setStatusBanner(
            if (next) "Always-On Listening active — speak naturally."
            else "Always-On Listening paused."
        )
    }

    fun setAppForeground(inForeground: Boolean) {
        appInForeground = inForeground
        if (inForeground) {
            if (settings.value.alwaysOnListening && hardware.hasAudioPermission()) {
                scheduleAlwaysOnRearm(300L)
            }
        } else {
            alwaysOnRearmJob?.cancel()
            if (settings.value.alwaysOnListening) {
                hardware.stopListening()
            }
        }
    }

    private fun scheduleAlwaysOnRearm(delayMs: Long) {
        alwaysOnRearmJob?.cancel()
        if (!settings.value.alwaysOnListening || !appInForeground || _codeBlackActive.value) return
        if (!hardware.hasAudioPermission()) return
        alwaysOnRearmJob = viewModelScope.launch {
            delay(delayMs)
            if (settings.value.alwaysOnListening &&
                appInForeground &&
                !_codeBlackActive.value &&
                !_isTaskRunning.value &&
                !hardware.isSpeaking.value &&
                !hardware.isListening.value
            ) {
                hardware.startListening()
            }
        }
    }

    fun startNewSession() {
        activeJob?.cancel()
        _isTaskRunning.value = false
        _activeTaskStatus.value = null
        _messages.value = emptyList()
        _jarvisCaption.value = "Standing by, ${settings.value.userName}."
    }

    fun stopActiveTask() {
        activeJob?.cancel()
        _isTaskRunning.value = false
        _activeTaskStatus.value = null
        _visualState.value = JarvisVisualState.IDLE
        hardware.stopSpeaking()
        hardware.stopListening()
        appendMessage(ChatMessage(role = ChatRole.SYSTEM, content = "Active task stopped."))
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun setStatusBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun dismissProactiveSuggestion() {
        _proactiveSuggestion.value = null
    }

    fun dismissChargingOverlay() {
        _showChargingOverlay.value = false
    }

    fun openChargingOverlay() {
        _showChargingOverlay.value = true
    }

    fun setAirGesturesHudVisible(visible: Boolean) {
        _showAirGesturesHud.value = visible
    }

    fun triggerCodeBlack() {
        hardware.stopSpeaking()
        _codeBlackActive.value = true
    }

    fun disarmCodeBlack() {
        _codeBlackActive.value = false
        hardware.speak("Protocol disarmed. Welcome back, ${settings.value.userName}.")
        setStatusBanner("Code Black disarmed.")
    }

    fun toggleMacroRecording() {
        val a11y = AgentAccessibilityService.instance()
        val currentlyRecording = settings.value.macroRecording
        if (!currentlyRecording) {
            if (a11y == null) {
                setStatusBanner("Enable Accessibility Service to record screen macros.")
                return
            }
            a11y.startMacroRecording()
            settingsRepo.update { it.copy(macroRecording = true) }
            setStatusBanner("Macro recording started. Perform actions in any app, then tap Macro again.")
        } else {
            val steps = a11y?.stopMacroRecording().orEmpty()
            settingsRepo.update { it.copy(macroRecording = false) }
            if (steps.isNotEmpty()) {
                val skill = Skill(
                    name = "Macro #${dataRepo.skills.value.size + 1}",
                    triggerPhrase = "run macro ${dataRepo.skills.value.size + 1}",
                    steps = steps
                )
                dataRepo.addSkill(skill)
                setStatusBanner("Saved ${skill.name} with ${steps.size} steps.")
            } else {
                setStatusBanner("No actions recorded.")
            }
        }
    }

    fun submitPrompt(rawInput: String, speakReply: Boolean = false) {
        val input = rawInput.trim()
        if (input.isBlank()) return
        if (settings.value.emotionalSensing) _detectedEmotion.value = detectEmotion(input)
        appendMessage(ChatMessage(role = ChatRole.USER, content = input))
        _jarvisCaption.value = input

        val localReply = handleLocalCommand(input)
        if (localReply != null) {
            appendMessage(ChatMessage(role = ChatRole.ASSISTANT, content = localReply))
            _jarvisCaption.value = localReply
            val isSwLocal = settings.value.assistantLanguage == AssistantLanguage.SWAHILI || looksLikeSwahili(localReply)
            if (speakReply) {
                lastSpokenReply = localReply
                hardware.speak(localReply, languageHintSwahili = isSwLocal)
            }
            saveHistory(input, settings.value.activeMode, TaskStatus.COMPLETED, listOf("User: $input", "Assistant: $localReply"))
            return
        }

        val matchedWorkflow = dataRepo.workflows.value.firstOrNull {
            it.enabled && input.lowercase().contains(it.triggerPhrase.lowercase())
        }
        if (matchedWorkflow != null) {
            runWorkflow(matchedWorkflow, speakReply)
            return
        }

        activeJob?.cancel()
        // Flip UI into THINKING immediately on the current frame for instant tactile feedback
        _isTaskRunning.value = true
        _visualState.value = JarvisVisualState.THINKING
        _activeTaskStatus.value = if (settings.value.activeMode == AppMode.AGENT) "Scanning screen…" else "Thinking…"
        activeJob = viewModelScope.launch {
            if (settings.value.activeMode == AppMode.AGENT) runAgentLoop(input, speakReply)
            else runChatCompletion(input, speakReply)
        }
    }

    private fun handleLocalCommand(input: String): String? {
        val low = input.lowercase().trim()
        val isSw = settings.value.assistantLanguage == AssistantLanguage.SWAHILI || looksLikeSwahili(input)
        if (isSw) {
            swahiliGreetingReply(input, settings.value.userName)?.let { return it }
        }
        return when {
            low == "nyamaza" || low == "tulia" || low == "acha kuongea" || low == "stop speaking" -> {
                hardware.stopSpeaking()
                if (isSw) "Sawa, nimenyamaza." else "Audio silenced."
            }
            low == "rudia" || low == "sema tena" || low == "repeat" -> {
                if (lastSpokenReply.isNotBlank()) lastSpokenReply
                else if (isSw) "Bado sijasema kitu cha kurudia." else "Nothing to repeat yet."
            }
            low.contains("saa ngapi") -> {
                val cal = Calendar.getInstance()
                val timeStr = formatSwahiliTime(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
                "Sasa ni $timeStr."
            }
            low.contains("tarehe") -> formatSwahiliDateNow()
            low.contains("code black") || low.contains("lockdown") -> {
                triggerCodeBlack()
                if (isSw) "Itifaki ya dharura Code Black imewashwa." else "Engaging Code Black lockdown."
            }
            low.contains("flashlight on") || low.contains("torch on") || low.contains("washa tochi") -> {
                hardware.toggleTorch(true)
                if (isSw) "Tochi imewashwa." else "Flashlight engaged."
            }
            low.contains("flashlight off") || low.contains("torch off") || low.contains("zima tochi") -> {
                hardware.toggleTorch(false)
                if (isSw) "Tochi imezimwa." else "Flashlight powered down."
            }
            low.contains("see screen") || low.contains("read screen") || low.contains("what is on my screen") ||
                low.contains("soma skrini") || low.contains("angalia skrini") || low.contains("tazama skrini") ||
                low.contains("nini kipo kwenye skrini") -> {
                analyzeCurrentScreen(popup = true, speakReply = true)
                if (isSw) "Ninaangalia skrini yako sasa." else "Scanning your screen now…"
            }
            low.contains("diagnostic") || low.contains("system status") || low.contains("hali ya simu") || low.contains("uchunguzi") ->
                if (isSw) hardware.getDiagnosticsSummarySwahili() else hardware.getDiagnosticsSummary()
            low.contains("screen time") || low.contains("most used apps") -> hardware.getTopUsedAppsSummary()
            low.startsWith("add todo ") || low.startsWith("add task ") || low.startsWith("ongeza kazi ") -> {
                val title = input.substringAfter(" ").substringAfter(" ").trim()
                if (title.isNotBlank()) {
                    addTodo(title)
                    if (isSw) "Nimeongeza kazi: $title." else "Added task: \"$title\"."
                } else null
            }
            low.startsWith("remember ") || low.startsWith("kumbuka ") -> {
                val fact = input.substringAfter(" ").trim()
                addMemoryFact(fact)
                if (isSw) "Nimehifadhi kwenye kumbukumbu: $fact." else "Committed to cloud memory: \"$fact\"."
            }
            (low.startsWith("open ") || low.startsWith("fungua ")) && settings.value.activeMode != AppMode.CHAT -> {
                val appName = input.substringAfter(" ").trim()
                if (hardware.launchAppByName(appName)) {
                    if (isSw) "Ninafungua $appName." else "Launching $appName."
                } else null
            }
            (low.contains("volume ") || low.contains("sauti ")) && DIGIT_REGEX.containsMatchIn(low) -> {
                val pct = DIGIT_REGEX.find(low)?.value?.toIntOrNull() ?: return null
                val calibrated = hardware.setMediaVolumePercent(pct)
                if (isSw) "Sauti imewekwa asilimia $calibrated." else "Media volume calibrated to $calibrated%."
            }
            low.contains("charging") || low.contains("battery") || low.contains("betri") || low.contains("chaji") -> {
                val b = hardware.readBatteryTelemetry()
                if (isSw) {
                    val src = when (b.powerSource) {
                        "AC Fast Charge" -> "chaji ya haraka"
                        "USB" -> "kebo ya USB"
                        "Wireless Coil" -> "chaji isiyo na waya"
                        else -> "betri"
                    }
                    "Betri ipo asilimia ${b.batteryPercent} kupitia $src, na joto ni nyuzi ${"%.1f".format(b.temperatureC)}."
                } else {
                    "Battery is at ${b.batteryPercent}% (${b.powerSource}, ${"%.1f".format(b.temperatureC)}°C, ${b.health})."
                }
            }
            else -> null
        }
    }

    private suspend fun runChatCompletion(input: String, speakReply: Boolean) {
        _isTaskRunning.value = true
        _visualState.value = JarvisVisualState.THINKING
        _activeTaskStatus.value = "Thinking…"
        appendMessage(ChatMessage(role = ChatRole.ASSISTANT, content = "", isStreaming = true))

        val isVoiceMode = settings.value.activeMode == AppMode.JARVIS
        val wantSwahili = settings.value.assistantLanguage == AssistantLanguage.SWAHILI ||
            (settings.value.assistantLanguage == AssistantLanguage.AUTO && looksLikeSwahili(input))
        val sysPrompt = buildContextualSystemPrompt(compact = isVoiceMode, userText = input)
        val useFirebaseAi = settings.value.providerId == "firebase_ai"

        var lastUiUpdateMs = 0L
        var spokenUpTo = 0
        var startedSpeaking = false

        val streamTtsPerSentence = speakReply && !(wantSwahili && settings.value.neuralSwahiliVoice)
        val onToken: (String) -> Unit = { partial ->
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastUiUpdateMs >= STREAM_UI_THROTTLE_MS) {
                lastUiUpdateMs = now
                updateLastAssistantMessage(partial, streaming = true)
                _jarvisCaption.value = partial.take(180)
            }
            if (streamTtsPerSentence) {
                val tail = partial.substring(spokenUpTo)
                val match = SENTENCE_BOUNDARY_REGEX.findAll(tail).lastOrNull()
                if (match != null) {
                    val endOffset = match.range.last + 1
                    if (endOffset >= 6) {
                        val sentence = tail.substring(0, endOffset).trim()
                        if (sentence.isNotEmpty()) {
                            hardware.speakQueued(
                                sentence,
                                flushFirst = !startedSpeaking,
                                languageHintSwahili = wantSwahili
                            )
                            startedSpeaking = true
                        }
                        spokenUpTo += endOffset
                    }
                }
            }
        }

        // Route Swahili turns to gemini-4-hydrogen (fastMode = false) for markedly cleaner Kiswahili Sanifu grammar
        val result = if (useFirebaseAi) {
            firebaseAi.chatStream(
                messages = _messages.value.dropLast(1),
                systemPrompt = sysPrompt,
                fastMode = isVoiceMode && !wantSwahili,
                onStreamToken = onToken
            )
        } else {
            aiClient.chatCompletion(
                settings = settings.value,
                messages = _messages.value.dropLast(1),
                systemPromptOverride = sysPrompt,
                onStreamToken = onToken
            )
        }

        result.onSuccess { reply ->
            val finalReply = reply.ifBlank { "No response returned by the model." }
            updateLastAssistantMessage(finalReply, streaming = false)
            _jarvisCaption.value = finalReply.take(220)
            if (speakReply) {
                lastSpokenReply = finalReply
                if (streamTtsPerSentence && spokenUpTo > 0 && spokenUpTo < finalReply.length) {
                    val remainder = finalReply.substring(spokenUpTo).trim()
                    if (remainder.isNotEmpty()) {
                        hardware.speakQueued(
                            remainder,
                            flushFirst = !startedSpeaking,
                            languageHintSwahili = wantSwahili
                        )
                    }
                } else if (!startedSpeaking) {
                    // For neural Swahili TTS, synthesize the full reply in one pass for smooth, cohesive intonation
                    hardware.speak(finalReply, languageHintSwahili = wantSwahili)
                }
            }
            saveHistory(input, settings.value.activeMode, TaskStatus.COMPLETED, listOf("User: $input", "Assistant: $finalReply"))
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Request failed."
            updateLastAssistantMessage(msg, streaming = false)
            _jarvisCaption.value = msg
            _visualState.value = JarvisVisualState.ERROR
            saveHistory(input, settings.value.activeMode, TaskStatus.FAILED, listOf("User: $input", "Error: $msg"))
        }

        _isTaskRunning.value = false
        _activeTaskStatus.value = null
        if (!hardware.isSpeaking.value) _visualState.value = JarvisVisualState.IDLE
    }

    private suspend fun runAgentLoop(goal: String, speakReply: Boolean) {
        _isTaskRunning.value = true
        _visualState.value = JarvisVisualState.THINKING
        val logs = mutableListOf("User: $goal")
        val a11y = AgentAccessibilityService.instance()
        if (a11y == null) {
            appendMessage(
                ChatMessage(
                    role = ChatRole.SYSTEM,
                    content = "Accessibility Service is off. Answering via AI instead — enable it in Settings → Permissions for screen automation."
                )
            )
            runChatCompletion(goal, speakReply)
            return
        }

        val maxSteps = settings.value.maxSteps.coerceIn(1, 30)
        var completed = false
        for (stepIdx in 1..maxSteps) {
            _activeTaskStatus.value = "Agent step $stepIdx / $maxSteps…"
            val screenDump = a11y.dumpScreenSummary()
            val prompt = """
                Goal: $goal
                Step: $stepIdx/$maxSteps
                Current screen:
                $screenDump

                Respond ONLY with a single JSON object:
                {"action":"click","target":"button text","thought":"..."}
                {"action":"type","text":"hello","thought":"..."}
                {"action":"scroll","direction":"down","thought":"..."}
                {"action":"back","thought":"..."}
                {"action":"home","thought":"..."}
                {"action":"done","thought":"final summary for the user"}
            """.trimIndent()

            val resp = if (settings.value.providerId == "firebase_ai") {
                firebaseAi.simplePrompt(
                    systemPrompt = "You are an Android UI automation agent. Output strictly valid JSON with no markdown fences.",
                    userPrompt = prompt,
                    fastMode = true,
                    maxOutputTokens = 512
                )
            } else {
                aiClient.simplePrompt(settings.value, "You are an Android UI automation agent. Output strictly valid JSON with no markdown fences.", prompt)
            }
            val raw = resp.getOrElse {
                val errMsg = it.localizedMessage ?: "Agent step failed."
                appendMessage(ChatMessage(role = ChatRole.SYSTEM, content = errMsg))
                logs.add("Error: $errMsg")
                break
            }

            val step = parseTaskStep(raw)
            if (step == null) {
                appendMessage(ChatMessage(role = ChatRole.ASSISTANT, content = raw))
                logs.add("Assistant: $raw")
                completed = true
                break
            }

            val desc = "Step $stepIdx: ${step.action.uppercase()} ${step.target ?: step.text ?: step.direction ?: ""}".trim()
            appendMessage(ChatMessage(role = ChatRole.ACTION, content = desc))
            logs.add("Action: $desc")

            val ok = when (step.action.lowercase()) {
                "click" -> {
                    val t = step.target.orEmpty()
                    if (step.x != null && step.y != null) a11y.clickAt(step.x.toFloat(), step.y.toFloat())
                    else if (t.isNotBlank()) a11y.clickByText(t) else false
                }
                "type" -> a11y.typeIntoFocused(step.text.orEmpty())
                "scroll" -> a11y.scroll(step.direction ?: "down")
                "back" -> a11y.pressBack()
                "home" -> a11y.pressHome()
                "done" -> {
                    val summary = step.thought ?: "Task completed."
                    appendMessage(ChatMessage(role = ChatRole.ASSISTANT, content = summary))
                    _jarvisCaption.value = summary
                    if (speakReply) hardware.speak(summary)
                    logs.add("Assistant: $summary")
                    completed = true
                    true
                }
                else -> false
            }
            if (completed) break
            if (!ok) logs.add("System: Action ${step.action} reported false.")
            delay(settings.value.stepDelayMs.toLong().coerceIn(150L, 4000L))
        }

        saveHistory(goal, AppMode.AGENT, if (completed) TaskStatus.COMPLETED else TaskStatus.FAILED, logs)
        _isTaskRunning.value = false
        _activeTaskStatus.value = null
        _visualState.value = JarvisVisualState.IDLE
    }

    private fun parseTaskStep(raw: String): TaskStep? = runCatching {
        val cleaned = raw.substringAfter('{', "").substringBeforeLast('}', "")
        if (cleaned.isBlank()) return null
        val obj = JSONObject("{$cleaned}")
        TaskStep(
            action = obj.optString("action").ifBlank { return null },
            target = obj.optString("target").ifBlank { null },
            x = if (obj.has("x")) obj.optInt("x") else null,
            y = if (obj.has("y")) obj.optInt("y") else null,
            text = obj.optString("text").ifBlank { null },
            direction = obj.optString("direction").ifBlank { null },
            thought = obj.optString("thought").ifBlank { null }
        )
    }.getOrNull()

    fun runWorkflow(workflow: JarvisWorkflow, speakReply: Boolean = true) {
        val openTodos = todos.value.count { !it.done }
        val diag = hardware.getDiagnosticsSummary()
        val summary = buildString {
            appendLine("${workflow.name} executed.")
            when (workflow.id) {
                "morning_briefing" -> {
                    appendLine("Open tasks: $openTodos • Scheduled events: ${calendar.value.size}")
                    append(diag)
                }
                "focus_protocol" -> {
                    hardware.setMediaVolumePercent(20)
                    append("Media volume lowered to 20%. $openTodos open tasks remaining.")
                }
                "night_shutdown" -> {
                    hardware.toggleTorch(false)
                    append("Torch off. ${hardware.readBatteryTelemetry().batteryPercent}% battery. $openTodos tasks carried to tomorrow.")
                }
                else -> append(diag)
            }
        }.trim()
        appendMessage(ChatMessage(role = ChatRole.ASSISTANT, content = summary))
        _jarvisCaption.value = summary.take(200)
        if (speakReply) hardware.speak(summary)
    }

    fun runMultiTaskDecoupler(rawCommand: String) {
        val parts = rawCommand.split(SPLIT_TASK_REGEX)
            .map { it.trim() }.filter { it.length > 2 }
        if (parts.isEmpty()) return
        val newTasks = parts.map { DecoupledTask(title = it, status = "Queued", progress = 0.1f) }
        _decoupledTasks.value = newTasks + _decoupledTasks.value
        viewModelScope.launch {
            newTasks.forEach { task ->
                updateDecoupledTask(task.id, "Running", 0.55f)
                delay(120L)
                val local = handleLocalCommand(task.title)
                updateDecoupledTask(task.id, "Done", 1f, local ?: "Queued into execution log.")
            }
        }
    }

    private fun updateDecoupledTask(id: String, status: String, progress: Float, summary: String = "") {
        _decoupledTasks.value = _decoupledTasks.value.map {
            if (it.id == id) it.copy(status = status, progress = progress, resultSummary = summary) else it
        }
    }

    fun evolveHermesSelf() {
        val stats = "Sessions: ${history.value.size} | Tasks: ${todos.value.size} | Memories: ${memories.value.size}"
        val updatedUser = dataRepo.userMd.value.trimEnd() +
            "\n- Auto-evolution checkpoint: $stats (style: ${settings.value.personalityArchetype.label})."
        saveHermesDocs(dataRepo.soulMd.value, updatedUser, dataRepo.agentMd.value)
    }

    fun runBrainDump(rawText: String) {
        val lines = rawText.lines().map { it.trim().removePrefix("-").removePrefix("*").trim() }.filter { it.isNotBlank() }
        var todoCount = 0; var noteCount = 0; var eventCount = 0
        lines.forEach { line ->
            val low = line.lowercase()
            when {
                low.contains("meet") || low.contains("tomorrow") || low.contains("pm") || low.contains("am") || low.contains("call ") -> {
                    addCalendarEvent(line, "Scheduled"); eventCount++
                }
                low.startsWith("note:") || low.contains("idea:") || line.length > 60 -> {
                    addNote(line.take(32), line, "Brain Dump"); noteCount++
                }
                else -> {
                    addTodo(line, if (low.contains("urgent") || low.contains("!")) 2 else 1); todoCount++
                }
            }
        }
        setStatusBanner("Brain Dump synced to cloud: $todoCount tasks, $eventCount events, $noteCount notes.")
    }

    fun translateText(text: String, fromLang: String, toLang: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val isSwTarget = toLang.contains("swahili", ignoreCase = true)
            val sys = if (isSwTarget) {
                "Translate accurately into warm, natural, spoken standard East African Swahili (Kiswahili Sanifu). Avoid literal word-for-word phrasing and abbreviations. Return only the spoken Swahili translation."
            } else {
                "Translate accurately from $fromLang to $toLang. Return only the translated sentence."
            }
            val res = if (settings.value.providerId == "firebase_ai") {
                firebaseAi.simplePrompt(sys, text, fastMode = !isSwTarget, maxOutputTokens = 1024)
            } else aiClient.simplePrompt(settings.value, sys, text)
            val translated = res.getOrElse { "Translation error: ${it.localizedMessage}" }
            _polyglotMessages.value = listOf(
                PolyglotMessage(original = text, translated = translated, fromLang = fromLang, toLang = toLang)
            ) + _polyglotMessages.value
            hardware.speak(translated, languageHintSwahili = isSwTarget)
        }
    }

    fun solveOpticalProblem(mode: OpticalSolveMode, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val sys = "You are Jarvis Optical Solver in mode '${mode.label}'. Give a concise final answer first, followed by numbered steps."
            val res = if (settings.value.providerId == "firebase_ai") firebaseAi.simplePrompt(sys, text)
            else aiClient.simplePrompt(settings.value, sys, text)
            val output = res.getOrElse { "AI error: ${it.localizedMessage}" }
            val lines = output.lines().map { it.trim() }.filter { it.isNotBlank() }
            _opticalResult.value = OpticalSolveResult(mode, text, lines.firstOrNull().orEmpty(), lines.drop(1))
        }
    }

    fun scanAirspace(lat: Double = 37.7749, lon: Double = -122.4194) {
        viewModelScope.launch { _radarState.value = radarService.scanOverhead(lat, lon) }
    }

    fun runNetworkAudit() {
        viewModelScope.launch { _networkAudit.value = networkAuditService.runAudit() }
    }

    fun triggerHomeAssistant(entityDomain: String, service: String, entityId: String) {
        val baseUrl = settings.value.homeAssistantUrl.trim().trimEnd('/')
        val token = settings.value.homeAssistantToken.trim()
        if (baseUrl.isBlank() || token.isBlank()) {
            setStatusBanner("Set Home Assistant URL & Long-Lived Token in JARVIS Settings.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val req = Request.Builder()
                .url("$baseUrl/api/services/$entityDomain/$service")
                .header("Authorization", "Bearer $token")
                .post("""{"entity_id":"$entityId"}""".toRequestBody("application/json".toMediaType()))
                .build()
            val msg = runCatching {
                aiClient.getHttpClient().newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) "Home Assistant: $service executed on $entityId."
                    else "Home Assistant HTTP ${resp.code}."
                }
            }.getOrElse { "Home Assistant error: ${it.message}" }
            withContext(Dispatchers.Main) { setStatusBanner(msg) }
        }
    }

    private fun buildContextualSystemPrompt(compact: Boolean = false, userText: String = ""): String {
        val s = settings.value
        val memLimit = if (compact) 5 else 10
        val memSummary = memories.value.take(memLimit).joinToString("; ") { it.fact }
        val forceSwahili = s.assistantLanguage == AssistantLanguage.SWAHILI ||
            (s.assistantLanguage == AssistantLanguage.AUTO && looksLikeSwahili(userText))
        return buildString {
            appendLine(s.systemPrompt)
            when {
                forceSwahili -> appendLine(SWAHILI_FLUENCY_INSTRUCTIONS.trim())
                s.assistantLanguage == AssistantLanguage.AUTO -> appendLine(AUTO_LANGUAGE_INSTRUCTIONS.trim())
                else -> appendLine("Respond in clear, crisp English.")
            }
            appendLine("Persona: ${s.personalityArchetype.label} (${s.personalityArchetype.tagline}). Address user as ${s.userName}.")
            appendLine("Formality: ${(s.formalityLevel * 100).toInt()}%, Humor: ${(s.humorLevel * 100).toInt()}%.")
            if (compact) appendLine("Respond immediately in 1–3 crisp spoken sentences unless asked for detail.")
            if (memSummary.isNotBlank()) appendLine("Known user facts: $memSummary")
            val soul = dataRepo.soulMd.value
            if (compact) appendLine(soul.take(400)) else appendLine(soul)
        }.trim()
    }

    fun analyzeCameraFrame(
        bitmap: Bitmap,
        mode: VisionMode,
        customQuestion: String = "",
        popUpOnScreen: Boolean = false,
        speakReply: Boolean = true
    ) {
        if (_cameraVisionLoading.value) return
        _cameraVisionLoading.value = true
        val wantSw = settings.value.assistantLanguage == AssistantLanguage.SWAHILI ||
            (settings.value.assistantLanguage == AssistantLanguage.AUTO && looksLikeSwahili(customQuestion))

        viewModelScope.launch {
            val langNote = if (wantSw) {
                "Answer ONLY in clear, natural standard East African Swahili (Kiswahili Sanifu), short enough to read aloud cleanly."
            } else {
                "Answer clearly and concisely in 1–3 crisp sentences suitable for reading aloud."
            }
            val modePrompt = when (mode) {
                VisionMode.GESTURE -> """
                    Inspect the camera image carefully for any hand gesture, pose, or face expression.
                    Start your answer with one short tag if a clear hand gesture is visible:
                    [GESTURE:OPEN_PALM], [GESTURE:PEACE], [GESTURE:THUMBS_UP], [GESTURE:WAVE], [GESTURE:FIST], or [GESTURE:NONE].
                    Then briefly describe the gesture and any notable object/person in view.
                    ${if (customQuestion.isNotBlank()) "User question: $customQuestion" else ""}
                    $langNote
                """.trimIndent()
                VisionMode.SCENE -> """
                    Describe the main objects, scene, or items visible in this camera image clearly and practically.
                    ${if (customQuestion.isNotBlank()) "User question: $customQuestion" else ""}
                    $langNote
                """.trimIndent()
                VisionMode.TEXT -> """
                    Read and summarize all readable text, signs, numbers, or equations visible in this camera image.
                    ${if (customQuestion.isNotBlank()) "User question: $customQuestion" else ""}
                    $langNote
                """.trimIndent()
            }

            val result = firebaseAi.analyzeVision(
                bitmap = bitmap,
                userPrompt = modePrompt,
                systemPrompt = if (wantSw) SWAHILI_FLUENCY_INSTRUCTIONS.trim() else AUTO_LANGUAGE_INSTRUCTIONS.trim(),
                maxOutputTokens = 512
            )

            _cameraVisionLoading.value = false
            result.onSuccess { raw ->
                val tag = Regex("\\[GESTURE:([A-Z_]+)]").find(raw)?.groupValues?.getOrNull(1)
                val cleanText = raw.replace(Regex("\\[GESTURE:[A-Z_]+]\\s*"), "").trim()
                val label = when (tag) {
                    "OPEN_PALM" -> if (wantSw) "Mkono Wazi" else "Open Palm"
                    "PEACE" -> if (wantSw) "Alama ya Amani (V)" else "Peace Sign"
                    "THUMBS_UP" -> if (wantSw) "Kidole Juu" else "Thumbs Up"
                    "WAVE" -> if (wantSw) "Kupunga Mkono" else "Wave"
                    "FIST" -> if (wantSw) "Ngumi" else "Fist"
                    else -> null
                }
                _lastCameraGestureLabel.value = label
                _cameraVisionResult.value = cleanText
                _jarvisCaption.value = cleanText.take(200)

                if (settings.value.cameraGestureActions && mode == VisionMode.GESTURE) {
                    when (tag) {
                        "OPEN_PALM" -> hardware.stopSpeaking()
                        "PEACE" -> hardware.toggleTorch()
                        "WAVE" -> hardware.hapticTick()
                        else -> Unit
                    }
                }

                if (popUpOnScreen) {
                    val title = if (wantSw) "KAMERA YA JARVIS" else "CAMERA VISION"
                    showVisionPopup(title, cleanText)
                }
                if (speakReply && tag != "OPEN_PALM") {
                    hardware.speak(cleanText, languageHintSwahili = wantSw)
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Camera analysis failed."
                _cameraVisionResult.value = msg
                setStatusBanner(msg)
            }
        }
    }

    fun analyzeCurrentScreen(
        customQuestion: String = "",
        popup: Boolean = true,
        speakReply: Boolean = true
    ) {
        val wantSw = settings.value.assistantLanguage == AssistantLanguage.SWAHILI ||
            (settings.value.assistantLanguage == AssistantLanguage.AUTO && looksLikeSwahili(customQuestion))
        val a11y = AgentAccessibilityService.instance()
        if (a11y == null) {
            val msg = if (wantSw) {
                "Washa Accessibility Service katika Settings → Permissions ili JARVIS aweze kuona na kusoma skrini."
            } else {
                "Enable Accessibility Service in Settings → Permissions so JARVIS can see and read your screen."
            }
            setStatusBanner(msg)
            if (popup) showVisionPopup(if (wantSw) "SKRINI YA JARVIS" else "SCREEN VISION", msg)
            return
        }

        viewModelScope.launch {
            val screenText = a11y.dumpScreenSummary(maxNodes = 90)
            val screenshot = a11y.captureScreenBitmap(maxDim = 1024)
            val prompt = buildString {
                appendLine(
                    if (screenshot != null) {
                        "Look closely at this phone screenshot and the accessibility hierarchy below. Explain clearly what is currently on the screen, key buttons/messages/info, and any helpful next step."
                    } else {
                        "Read this active Android screen hierarchy and explain clearly what is on the screen, key messages/buttons, and any helpful next step."
                    }
                )
                if (customQuestion.isNotBlank()) appendLine("User question: $customQuestion")
                appendLine("Screen hierarchy:\n$screenText")
                appendLine(
                    if (wantSw) {
                        "Answer strictly in clear, natural standard East African Swahili (Kiswahili Sanifu), 2–4 concise sentences ready to read aloud."
                    } else {
                        "Answer clearly in 2–4 concise sentences ready to pop up and read aloud."
                    }
                )
            }

            val result = firebaseAi.analyzeVision(
                bitmap = screenshot,
                userPrompt = prompt,
                systemPrompt = if (wantSw) SWAHILI_FLUENCY_INSTRUCTIONS.trim() else AUTO_LANGUAGE_INSTRUCTIONS.trim(),
                maxOutputTokens = 768
            )

            result.onSuccess { reply ->
                val title = if (wantSw) "SKRINI YA JARVIS" else "SCREEN VISION"
                _jarvisCaption.value = reply.take(220)
                appendMessage(ChatMessage(role = ChatRole.ASSISTANT, content = "[$title]\n$reply"))
                if (popup) {
                    showVisionPopup(title, reply)
                }
                if (speakReply) {
                    hardware.speak(reply, languageHintSwahili = wantSw)
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not analyze screen."
                setStatusBanner(msg)
                if (popup) showVisionPopup("SCREEN VISION", msg)
            }
        }
    }

    fun showVisionPopup(title: String, body: String) {
        if (hardware.canDrawOverlays()) {
            settingsRepo.update { it.copy(floatingCopilotEnabled = true) }
            JarvisOverlayService.showInsightPopup(appContext, title, body)
        } else {
            setStatusBanner("Enable Display Over Other Apps to pop insights on screen.\n$body")
        }
    }

    private fun detectEmotion(text: String): DetectedEmotion {
        val low = text.lowercase()
        return when {
            listOf("stressed", "urgent", "panic", "overwhelmed", "deadline", "haraka", "msongo", "shida").any { it in low } -> DetectedEmotion.STRESSED
            listOf("tired", "sleepy", "exhausted", "late", "nimechoka", "usingizi", "choka").any { it in low } -> DetectedEmotion.TIRED
            listOf("awesome", "great", "thanks", "happy", "amazing", "asante", "ahsante", "safi", "poa", "vizuri", "nzuri").any { it in low } -> DetectedEmotion.HAPPY
            low.contains("?") || low.startsWith("why ") || low.startsWith("how ") || low.startsWith("kwa nini") || low.startsWith("vipi") -> DetectedEmotion.CURIOUS
            else -> DetectedEmotion.NEUTRAL
        }
    }

    private fun refreshProactiveSuggestion() {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val battery = hardware.readBatteryTelemetry()
        _proactiveSuggestion.value = when {
            battery.batteryPercent in 1..20 && !battery.isCharging -> ProactiveSuggestion(
                "low_battery", "Low Power (${battery.batteryPercent}%)",
                "Run diagnostics or activate Focus Protocol to conserve battery.", "run diagnostics"
            )
            hour in 6..10 -> ProactiveSuggestion(
                "morning", "Good morning, ${settings.value.userName}",
                "Ready to run your morning system briefing?", "good morning"
            )
            hour >= 22 -> ProactiveSuggestion(
                "night", "Late-hour stand-down",
                "Want to review pending tasks and power down?", "good night"
            )
            else -> null
        }
    }

    private fun appendMessage(message: ChatMessage) {
        _messages.value = _messages.value + message
    }

    private fun updateLastAssistantMessage(content: String, streaming: Boolean) {
        val list = _messages.value.toMutableList()
        val idx = list.indexOfLast { it.role == ChatRole.ASSISTANT }
        if (idx >= 0) {
            list[idx] = list[idx].copy(content = content, isStreaming = streaming)
            _messages.value = list
        }
    }

    private fun saveHistory(prompt: String, mode: AppMode, status: TaskStatus, logs: List<String>) {
        viewModelScope.launch {
            firestoreRepo.addHistoryEntry(
                prompt = prompt,
                mode = mode.name,
                status = status.name,
                logs = logs
            )
        }
    }

    fun prepareSignOut() {
        alwaysOnRearmJob?.cancel()
        activeJob?.cancel()
        JarvisOverlayService.onSeeScreenRequested = null
        JarvisOverlayService.onSpeakPopupRequested = null
        hardware.stopListening()
        hardware.stopSpeaking()
        JarvisOverlayService.stop(appContext)
    }

    override fun onCleared() {
        alwaysOnRearmJob?.cancel()
        JarvisOverlayService.onSeeScreenRequested = null
        JarvisOverlayService.onSpeakPopupRequested = null
        hardware.release()
        super.onCleared()
    }
}
