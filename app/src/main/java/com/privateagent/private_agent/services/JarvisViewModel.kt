package com.privateagent.private_agent.services

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.privateagent.private_agent.data.model.AppMode
import com.privateagent.private_agent.data.model.ChatMessage
import com.privateagent.private_agent.data.model.ChatRole
import com.privateagent.private_agent.data.model.DecoupledTask
import com.privateagent.private_agent.data.model.DetectedEmotion
import com.privateagent.private_agent.data.model.JarvisScreenStyle
import com.privateagent.private_agent.data.model.JarvisVisualState
import com.privateagent.private_agent.data.model.JarvisWorkflow
import com.privateagent.private_agent.data.model.NetworkAuditReport
import com.privateagent.private_agent.data.model.OpticalSolveMode
import com.privateagent.private_agent.data.model.OpticalSolveResult
import com.privateagent.private_agent.data.model.PolyglotMessage
import com.privateagent.private_agent.data.model.ProactiveSuggestion
import com.privateagent.private_agent.data.model.Skill
import com.privateagent.private_agent.data.model.TaskHistoryEntry
import com.privateagent.private_agent.data.model.TaskStatus
import com.privateagent.private_agent.data.model.TaskStep
import com.privateagent.private_agent.data.store.AppSettings
import com.privateagent.private_agent.data.store.LocalDataRepositories
import com.privateagent.private_agent.data.store.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Calendar

class JarvisViewModel(app: Application) : AndroidViewModel(app) {

    val settingsRepo = SettingsRepository(app)
    val dataRepo = LocalDataRepositories(app)
    val hardware = NativeHardwareController(app)
    private val aiClient = AiClient()
    private val radarService = AirspaceRadarService(aiClient.getHttpClient())
    private val networkAuditService = NetworkAuditService(app)

    val settings: StateFlow<AppSettings> = settingsRepo.settings
    val isAccessibilityConnected = AgentAccessibilityService.isConnected
    val isNotificationListenerConnected = InboxNotificationListenerService.isConnected
    val inboxItems = InboxNotificationListenerService.items
    val isListening = hardware.isListening
    val isSpeaking = hardware.isSpeaking
    val soundLevel = hardware.soundLevel
    val partialTranscript = hardware.partialTranscript
    val chargingTelemetry = hardware.chargingTelemetry
    val lastAirGesture = hardware.lastAirGesture
    val sentryAlertCount = hardware.sentryAlertCount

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

    private var activeJob: Job? = null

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
            }
        }
        hardware.onAirGesture = { gesture ->
            when (gesture) {
                "wave" -> {
                    if (isListening.value) hardware.stopListening() else hardware.startListening()
                }
                "double_wave" -> {
                    hardware.stopSpeaking()
                    setStatusBanner("Air Gesture: Double wave — audio silenced.")
                }
                "palm_hover" -> {
                    _showAirGesturesHud.value = true
                }
            }
        }
        hardware.onSentryMotion = { delta ->
            setStatusBanner("Sentry Alert: Motion impulse (${"%.1f".format(delta)} m/s²) detected.")
            if (settings.value.sentryModeEnabled) {
                triggerCodeBlack()
            }
        }
        hardware.onChargingConnected = { telemetry ->
            _showChargingOverlay.value = true
            if (settings.value.proactiveVoiceEnabled) {
                hardware.speak("Power link established at ${telemetry.batteryPercent} percent via ${telemetry.powerSource}.")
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
                if (speaking) _visualState.value = JarvisVisualState.SPEAKING
                else if (_visualState.value == JarvisVisualState.SPEAKING) _visualState.value = JarvisVisualState.IDLE
            }
        }
        viewModelScope.launch {
            settings.collect { s ->
                hardware.applyVoicePreset(s.voicePreset, s.speechRate, s.speechPitch)
                hardware.setAirGesturesEnabled(s.airGesturesEnabled)
                hardware.setSentryModeEnabled(s.sentryModeEnabled)
            }
        }

        refreshProactiveSuggestion()
    }

    fun setMode(mode: AppMode) {
        settingsRepo.update { it.copy(activeMode = mode) }
    }

    fun toggleJarvisStyle() {
        val next = if (settings.value.jarvisScreenStyle == JarvisScreenStyle.ARC_REACTOR) {
            JarvisScreenStyle.HOLOGRAM
        } else {
            JarvisScreenStyle.ARC_REACTOR
        }
        settingsRepo.update { it.copy(jarvisScreenStyle = next) }
    }

    fun toggleVoiceInput() {
        if (isListening.value) {
            hardware.stopListening()
        } else {
            hardware.startListening()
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
        if (settings.value.emotionalSensing) {
            _detectedEmotion.value = detectEmotion(input)
        }
        appendMessage(ChatMessage(role = ChatRole.USER, content = input))
        _jarvisCaption.value = input

        // Check quick local device commands first
        val localReply = handleLocalCommand(input)
        if (localReply != null) {
            appendMessage(ChatMessage(role = ChatRole.ASSISTANT, content = localReply))
            _jarvisCaption.value = localReply
            if (speakReply) hardware.speak(localReply)
            saveHistory(input, settings.value.activeMode, TaskStatus.COMPLETED, listOf("User: $input", "Assistant: $localReply"))
            return
        }

        // Check workflow match
        val matchedWorkflow = dataRepo.workflows.value.firstOrNull {
            it.enabled && input.lowercase().contains(it.triggerPhrase.lowercase())
        }
        if (matchedWorkflow != null) {
            runWorkflow(matchedWorkflow, speakReply)
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val mode = settings.value.activeMode
            if (mode == AppMode.AGENT) {
                runAgentLoop(input, speakReply)
            } else {
                runChatCompletion(input, speakReply)
            }
        }
    }

    private fun handleLocalCommand(input: String): String? {
        val low = input.lowercase()
        return when {
            low.contains("code black") || low.contains("lockdown") -> {
                triggerCodeBlack()
                "Engaging Code Black lockdown."
            }
            low.contains("flashlight on") || low.contains("torch on") -> {
                hardware.toggleTorch(true)
                "Flashlight engaged."
            }
            low.contains("flashlight off") || low.contains("torch off") -> {
                hardware.toggleTorch(false)
                "Flashlight powered down."
            }
            low.contains("diagnostic") || low.contains("system status") -> {
                hardware.getDiagnosticsSummary()
            }
            low.contains("screen time") || low.contains("most used apps") -> {
                hardware.getTopUsedAppsSummary()
            }
            low.startsWith("add todo ") || low.startsWith("add task ") -> {
                val title = input.substringAfter(" ").substringAfter(" ").trim()
                if (title.isNotBlank()) {
                    dataRepo.addTodo(title)
                    "Added task: \"$title\"."
                } else null
            }
            low.startsWith("remember ") -> {
                val fact = input.substringAfter(" ").trim()
                dataRepo.addMemoryFact(fact)
                "Committed to long-term memory: \"$fact\"."
            }
            low.startsWith("open ") && settings.value.activeMode != AppMode.CHAT -> {
                val appName = input.removePrefix("open ").removePrefix("Open ").trim()
                if (hardware.launchAppByName(appName)) "Launching $appName." else null
            }
            low.contains("volume ") && Regex("\\d+").containsMatchIn(low) -> {
                val pct = Regex("\\d+").find(low)?.value?.toIntOrNull() ?: return null
                val applied = hardware.setMediaVolumePercent(pct)
                "Media volume calibrated to $applied%."
            }
            low.contains("charging") || low.contains("battery") -> {
                val b = hardware.readBatteryTelemetry()
                "Battery is at ${b.batteryPercent}% (${b.powerSource}, ${"%.1f".format(b.temperatureC)}°C, ${b.health})."
            }
            else -> null
        }
    }

    private suspend fun runChatCompletion(input: String, speakReply: Boolean) {
        _isTaskRunning.value = true
        _visualState.value = JarvisVisualState.THINKING
        _activeTaskStatus.value = "Thinking…"
        val placeholder = ChatMessage(role = ChatRole.ASSISTANT, content = "", isStreaming = true)
        appendMessage(placeholder)

        val sysPrompt = buildContextualSystemPrompt()
        val result = aiClient.chatCompletion(
            settings = settings.value,
            messages = _messages.value.dropLast(1),
            systemPromptOverride = sysPrompt,
            onStreamToken = { partial ->
                updateLastAssistantMessage(partial, streaming = true)
                _jarvisCaption.value = partial.take(180)
            }
        )

        result.onSuccess { reply ->
            val finalReply = reply.ifBlank { "No response returned by the provider." }
            updateLastAssistantMessage(finalReply, streaming = false)
            _jarvisCaption.value = finalReply.take(220)
            saveHistory(input, settings.value.activeMode, TaskStatus.COMPLETED, listOf("User: $input", "Assistant: $finalReply"))
            if (speakReply) hardware.speak(finalReply)
        }.onFailure { err ->
            val msg = err.message ?: "Request failed."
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
            val msg = "Accessibility Service is not active. Responding in Chat mode instead, or enable it in Settings → Permissions for screen automation."
            appendMessage(ChatMessage(role = ChatRole.SYSTEM, content = msg))
            logs.add("System: $msg")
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

                Respond ONLY with a single JSON object using one of these actions:
                {"action":"click","target":"button text","thought":"..."}
                {"action":"type","text":"hello","thought":"..."}
                {"action":"scroll","direction":"down","thought":"..."}
                {"action":"back","thought":"..."}
                {"action":"home","thought":"..."}
                {"action":"done","thought":"final summary for the user"}
            """.trimIndent()

            val resp = aiClient.simplePrompt(
                settings = settings.value,
                systemPrompt = "You are an Android UI automation agent. Output strictly valid JSON with no markdown fences.",
                userPrompt = prompt
            )
            val raw = resp.getOrElse {
                val errMsg = it.message ?: "Agent step failed."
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
            delay(settings.value.stepDelayMs.toLong().coerceIn(300L, 4000L))
        }

        saveHistory(goal, AppMode.AGENT, if (completed) TaskStatus.COMPLETED else TaskStatus.FAILED, logs)
        _isTaskRunning.value = false
        _activeTaskStatus.value = null
        _visualState.value = JarvisVisualState.IDLE
    }

    private fun parseTaskStep(raw: String): TaskStep? {
        return runCatching {
            val cleaned = raw.substringAfter('{', missingDelimiterValue = "").substringBeforeLast('}', missingDelimiterValue = "")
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
    }

    fun runWorkflow(workflow: JarvisWorkflow, speakReply: Boolean = true) {
        val openTodos = dataRepo.todos.value.count { !it.done }
        val diag = hardware.getDiagnosticsSummary()
        val summary = buildString {
            appendLine("${workflow.name} executed.")
            when (workflow.id) {
                "morning_briefing" -> {
                    appendLine("Open tasks: $openTodos • Scheduled events: ${dataRepo.calendar.value.size}")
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
        val parts = rawCommand.split(Regex("\\b(and then|and|then|,)\\b", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.length > 2 }
        if (parts.isEmpty()) return
        val newTasks = parts.map { DecoupledTask(title = it, status = "Queued", progress = 0.1f) }
        _decoupledTasks.value = newTasks + _decoupledTasks.value

        viewModelScope.launch {
            newTasks.forEach { task ->
                updateDecoupledTask(task.id, "Running", 0.55f)
                delay(700L)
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
        val stats = "Sessions: ${dataRepo.history.value.size} | Tasks: ${dataRepo.todos.value.size} | Memories: ${dataRepo.memories.value.size}"
        val updatedUser = dataRepo.userMd.value.trimEnd() +
            "\n- Auto-evolution checkpoint: $stats (style: ${settings.value.personalityArchetype.label})."
        dataRepo.updateHermesDocs(user = updatedUser)
        setStatusBanner("Hermes self-evolution complete ($stats).")
    }

    fun runBrainDump(rawText: String) {
        val lines = rawText.lines().map { it.trim().removePrefix("-").removePrefix("*").trim() }.filter { it.isNotBlank() }
        var todoCount = 0
        var noteCount = 0
        var eventCount = 0
        lines.forEach { line ->
            val low = line.lowercase()
            when {
                low.contains("meet") || low.contains("tomorrow") || low.contains("pm") || low.contains("am") || low.contains("call ") -> {
                    dataRepo.addCalendarItem(title = line, dateTimeLabel = "Scheduled")
                    eventCount++
                }
                low.startsWith("note:") || low.contains("idea:") || line.length > 60 -> {
                    dataRepo.addNote(title = line.take(32), content = line, tag = "Brain Dump")
                    noteCount++
                }
                else -> {
                    dataRepo.addTodo(title = line, priority = if (low.contains("urgent") || low.contains("!")) 2 else 1)
                    todoCount++
                }
            }
        }
        setStatusBanner("Brain Dump sorted: $todoCount tasks, $eventCount events, $noteCount notes.")
    }

    fun translateText(text: String, fromLang: String, toLang: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val res = aiClient.simplePrompt(
                settings = settings.value,
                systemPrompt = "Translate accurately from $fromLang to $toLang. Return only the translated sentence.",
                userPrompt = text
            )
            val translated = res.getOrElse { "Configure an API key in Settings to translate (${it.message})" }
            _polyglotMessages.value = listOf(
                PolyglotMessage(original = text, translated = translated, fromLang = fromLang, toLang = toLang)
            ) + _polyglotMessages.value
            hardware.speak(translated)
        }
    }

    fun solveOpticalProblem(mode: OpticalSolveMode, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val res = aiClient.simplePrompt(
                settings = settings.value,
                systemPrompt = "You are Jarvis Optical Solver in mode '${mode.label}'. Give a concise final answer first, followed by numbered steps.",
                userPrompt = text
            )
            val output = res.getOrElse { "Provider unavailable: ${it.message}" }
            val lines = output.lines().map { it.trim() }.filter { it.isNotBlank() }
            _opticalResult.value = OpticalSolveResult(
                mode = mode,
                problem = text,
                solution = lines.firstOrNull().orEmpty(),
                steps = lines.drop(1)
            )
        }
    }

    fun scanAirspace(lat: Double = 37.7749, lon: Double = -122.4194) {
        viewModelScope.launch {
            _radarState.value = radarService.scanOverhead(lat, lon)
        }
    }

    fun runNetworkAudit() {
        viewModelScope.launch {
            _networkAudit.value = networkAuditService.runAudit()
        }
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

    private fun buildContextualSystemPrompt(): String {
        val s = settings.value
        val memories = dataRepo.memories.value.take(10).joinToString("; ") { it.fact }
        return buildString {
            appendLine(s.systemPrompt)
            appendLine("Persona: ${s.personalityArchetype.label} (${s.personalityArchetype.tagline}). Address user as ${s.userName}.")
            appendLine("Formality: ${(s.formalityLevel * 100).toInt()}%, Humor: ${(s.humorLevel * 100).toInt()}%.")
            if (memories.isNotBlank()) appendLine("Known user facts: $memories")
            appendLine(dataRepo.soulMd.value)
        }.trim()
    }

    private fun detectEmotion(text: String): DetectedEmotion {
        val low = text.lowercase()
        return when {
            listOf("stressed", "urgent", "panic", "overwhelmed", "deadline").any { it in low } -> DetectedEmotion.STRESSED
            listOf("tired", "sleepy", "exhausted", "late").any { it in low } -> DetectedEmotion.TIRED
            listOf("awesome", "great", "thanks", "happy", "amazing").any { it in low } -> DetectedEmotion.HAPPY
            low.contains("?") || low.startsWith("why ") || low.startsWith("how ") -> DetectedEmotion.CURIOUS
            else -> DetectedEmotion.NEUTRAL
        }
    }

    private fun refreshProactiveSuggestion() {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val openTodos = dataRepo.todos.value.count { !it.done }
        val battery = hardware.readBatteryTelemetry()
        _proactiveSuggestion.value = when {
            battery.batteryPercent in 1..20 && !battery.isCharging -> ProactiveSuggestion(
                "low_battery",
                "Low Power (${battery.batteryPercent}%)",
                "Run diagnostics or activate Focus Protocol to conserve battery.",
                "run diagnostics"
            )
            hour in 6..10 -> ProactiveSuggestion(
                "morning",
                "Good morning, ${settings.value.userName}",
                if (openTodos > 0) "You have $openTodos open tasks. Ready for your briefing?" else "Ready to run your morning system briefing?",
                "good morning"
            )
            hour >= 22 -> ProactiveSuggestion(
                "night",
                "Late-hour stand-down",
                "Want to review pending tasks and power down?",
                "good night"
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
        dataRepo.addHistoryEntry(
            TaskHistoryEntry(
                prompt = prompt,
                mode = mode,
                status = status,
                completedAtMs = System.currentTimeMillis(),
                stepCount = logs.size,
                logs = logs
            )
        )
    }

    override fun onCleared() {
        hardware.release()
        super.onCleared()
    }
}
