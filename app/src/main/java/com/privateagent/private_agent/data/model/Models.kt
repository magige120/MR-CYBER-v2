package com.privateagent.private_agent.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

enum class AppMode(val id: String, val label: String) {
    AGENT("agent", "Agent"),
    CHAT("chat", "Chat"),
    JARVIS("jarvis", "JARVIS");

    companion object {
        fun fromId(id: String): AppMode = entries.firstOrNull { it.id == id } ?: AGENT
    }
}

enum class JarvisScreenStyle(val id: String, val label: String) {
    ARC_REACTOR("arc_reactor", "Arc Reactor"),
    HOLOGRAM("jarvis", "Hologram");

    companion object {
        fun fromId(id: String): JarvisScreenStyle =
            entries.firstOrNull { it.id == id } ?: ARC_REACTOR
    }
}

enum class JarvisVisualState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

enum class ChatRole {
    USER,
    ASSISTANT,
    SYSTEM,
    ACTION
}

@Serializable
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val content: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false
)

enum class TaskStatus(val label: String) {
    RUNNING("Running"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

@Serializable
data class TaskHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val prompt: String,
    val mode: AppMode = AppMode.AGENT,
    val status: TaskStatus = TaskStatus.COMPLETED,
    val startedAtMs: Long = System.currentTimeMillis(),
    val completedAtMs: Long? = null,
    val stepCount: Int = 0,
    val logs: List<String> = emptyList()
)

@Serializable
data class TaskStep(
    val action: String,
    val target: String? = null,
    val x: Int? = null,
    val y: Int? = null,
    val x2: Int? = null,
    val y2: Int? = null,
    val text: String? = null,
    val direction: String? = null,
    val packageName: String? = null,
    val thought: String? = null
)

data class ScreenNode(
    val text: String,
    val contentDescription: String,
    val className: String,
    val viewId: String,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val label: String get() = text.ifBlank { contentDescription }.ifBlank { viewId.substringAfterLast('/') }
}

@Serializable
data class Skill(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val triggerPhrase: String,
    val steps: List<TaskStep> = emptyList(),
    val useCount: Int = 0,
    val lastUsedMs: Long = System.currentTimeMillis()
)

@Serializable
data class AiProviderPreset(
    val id: String,
    val name: String,
    val baseUrl: String,
    val defaultModel: String,
    val requiresApiKey: Boolean = true
) {
    companion object {
        val presets = listOf(
            AiProviderPreset("firebase_ai", "Gemini (Firebase AI)", "", "gemini-4-hydrogen", requiresApiKey = false),
            AiProviderPreset("deepseek", "DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
            AiProviderPreset("openai", "OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
            AiProviderPreset("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "openai/gpt-4o-mini"),
            AiProviderPreset("nvidia", "NVIDIA NIM", "https://integrate.api.nvidia.com/v1", "meta/llama-3.3-70b-instruct"),
            AiProviderPreset("ollama", "Ollama (Local)", "http://127.0.0.1:11434/v1", "llama3.2", requiresApiKey = false),
            AiProviderPreset("custom", "Custom", "", "")
        )

        fun byId(id: String): AiProviderPreset =
            presets.firstOrNull { it.id == id } ?: presets.first()
    }
}

@Serializable
data class TodoItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val notes: String = "",
    val priority: Int = 1, // 0 low, 1 normal, 2 high
    val done: Boolean = false,
    val dueAtMs: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class CalendarItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val dateTimeLabel: String,
    val location: String = "",
    val notes: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Serializable
data class NoteEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    val tag: String = "General",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class MemoryFact(
    val id: String = UUID.randomUUID().toString(),
    val fact: String,
    val category: String = "Preference",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class JarvisWorkflow(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String,
    val triggerPhrase: String,
    val steps: List<String>,
    val enabled: Boolean = true
)

enum class PersonalityArchetype(val id: String, val label: String, val tagline: String) {
    CLASSIC_BUTLER("butler", "Classic Butler", "Refined British wit and composed precision"),
    TACTICAL_CO_PILOT("tactical", "Tactical Co-Pilot", "Concise mission-first operational briefings"),
    SCIENCE_PARTNER("science", "Lab Partner", "Curious, analytical, and enthusiastic about systems"),
    CALM_SAGE("sage", "Calm Strategist", "Measured, minimal, and serene guidance");

    companion object {
        fun fromId(id: String): PersonalityArchetype =
            entries.firstOrNull { it.id == id } ?: CLASSIC_BUTLER
    }
}

enum class DetectedEmotion(val label: String) {
    NEUTRAL("Calm"),
    HAPPY("Upbeat"),
    STRESSED("Pressured"),
    TIRED("Fatigued"),
    CURIOUS("Inquisitive")
}

@Serializable
data class DecoupledTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val status: String = "Queued",
    val progress: Float = 0f,
    val resultSummary: String = ""
)

data class OverheadAircraft(
    val callsign: String,
    val country: String,
    val altitudeM: Int,
    val velocityMs: Int,
    val distanceKm: Double,
    val headingDeg: Float
)

data class SatellitePass(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val altitudeKm: Int,
    val distanceKm: Double
)

data class NetworkDevice(
    val ip: String,
    val mac: String,
    val hostname: String,
    val openPorts: List<Int>,
    val riskLevel: String
)

data class NetworkAuditReport(
    val subnet: String,
    val localIp: String,
    val scannedAtMs: Long = System.currentTimeMillis(),
    val devices: List<NetworkDevice> = emptyList(),
    val summary: String = ""
)

data class PolyglotMessage(
    val id: String = UUID.randomUUID().toString(),
    val original: String,
    val translated: String,
    val fromLang: String,
    val toLang: String,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class OpticalSolveMode(val label: String) {
    MATH("Equation / Math"),
    EXPLAIN("Explain Concept"),
    SUMMARIZE("Summarize Text"),
    CODE("Debug Code")
}

data class OpticalSolveResult(
    val mode: OpticalSolveMode,
    val problem: String,
    val solution: String,
    val steps: List<String> = emptyList()
)

data class ChargingTelemetry(
    val isCharging: Boolean = false,
    val batteryPercent: Int = 0,
    val temperatureC: Float = 0f,
    val voltageMv: Int = 0,
    val powerSource: String = "Battery",
    val health: String = "Good",
    val wattageEstimate: Float = 0f
)

data class InboxNotificationItem(
    val id: String,
    val appName: String,
    val packageName: String,
    val sender: String,
    val content: String,
    val timestampMs: Long
)

data class ProactiveSuggestion(
    val id: String,
    val title: String,
    val subtitle: String,
    val promptToRun: String
)

enum class AssistantLanguage(val id: String, val label: String, val localeTag: String) {
    AUTO("auto", "Auto (EN/SW)", "en-GB"),
    SWAHILI("sw", "Kiswahili", "sw-KE"),
    ENGLISH("en", "English", "en-GB");

    companion object {
        fun fromId(id: String): AssistantLanguage =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class VisionMode(val id: String, val label: String, val swahiliLabel: String) {
    GESTURE("gesture", "Gestures", "Ishara"),
    SCENE("scene", "Objects & Scene", "Vitu & Mandhari"),
    TEXT("text", "Read Text", "Soma Maandishi");

    companion object {
        fun fromId(id: String): VisionMode =
            entries.firstOrNull { it.id == id } ?: GESTURE
    }
}

enum class VoicePreset(val id: String, val label: String, val languageTag: String) {
    RYAN_UK("en-GB-RyanNeural", "Ryan (British Male)", "en-GB"),
    EMILY_IE("en-IE-EmilyNeural", "Emily (Irish Female)", "en-IE"),
    GUY_US("en-US-GuyNeural", "Guy (US Male)", "en-US"),
    LIBBY_UK("en-GB-LibbyNeural", "Libby (British Female)", "en-GB"),
    SWAHILI_KE("sw-KE-RafikiNeural", "Kiswahili (Kenya)", "sw-KE"),
    SWAHILI_TZ("sw-TZ-DaudiNeural", "Kiswahili (Tanzania)", "sw-TZ");

    companion object {
        fun fromId(id: String): VoicePreset =
            entries.firstOrNull { it.id == id } ?: RYAN_UK
    }
}
