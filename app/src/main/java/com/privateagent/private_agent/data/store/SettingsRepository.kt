package com.privateagent.private_agent.data.store

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.privateagent.private_agent.data.model.AiProviderPreset
import com.privateagent.private_agent.data.model.AppMode
import com.privateagent.private_agent.data.model.AssistantLanguage
import com.privateagent.private_agent.data.model.JarvisScreenStyle
import com.privateagent.private_agent.data.model.PersonalityArchetype
import com.privateagent.private_agent.data.model.VoicePreset
import com.privateagent.private_agent.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val onboardingComplete: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val activeMode: AppMode = AppMode.JARVIS,
    val jarvisScreenStyle: JarvisScreenStyle = JarvisScreenStyle.ARC_REACTOR,
    val providerId: String = "firebase_ai",
    val apiKey: String = "",
    val baseUrl: String = AiProviderPreset.byId("firebase_ai").baseUrl,
    val model: String = AiProviderPreset.byId("firebase_ai").defaultModel,
    val temperature: Float = 0.4f,
    val maxTokens: Int = 1024,
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val maxSteps: Int = 15,
    val stepDelayMs: Int = 400,
    val confirmSensitiveActions: Boolean = true,
    val alwaysOnListening: Boolean = false,
    val airGesturesEnabled: Boolean = false,
    val sentryModeEnabled: Boolean = false,
    val floatingCopilotEnabled: Boolean = false,
    val proactiveVoiceEnabled: Boolean = true,
    val assistantLanguage: AssistantLanguage = AssistantLanguage.AUTO,
    val neuralSwahiliVoice: Boolean = true,
    val voicePreset: VoicePreset = VoicePreset.RYAN_UK,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 0.96f,
    val cameraGestureActions: Boolean = true,
    val personalityArchetype: PersonalityArchetype = PersonalityArchetype.CLASSIC_BUTLER,
    val formalityLevel: Float = 0.72f,
    val humorLevel: Float = 0.45f,
    val emotionalSensing: Boolean = true,
    val userName: String = "Sir",
    val homeAssistantUrl: String = "",
    val homeAssistantToken: String = "",
    val commuteOrigin: String = "",
    val commuteDestination: String = "",
    val telegramBotToken: String = "",
    val telegramAllowedChatId: String = "",
    val telegramEnabled: Boolean = false,
    val codeBlackPinPhrase: String = "override alpha",
    val macroRecording: Boolean = false
) {
    companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "You are J.A.R.V.I.S., a private, composed, and highly capable AI assistant running on the user's Android device. Keep spoken responses concise, crisp, and genuinely helpful."
    }
}

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("jarvis_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings {
        val rawProvider = prefs.getString("provider_id", "firebase_ai") ?: "firebase_ai"
        val providerId = if (rawProvider == "gemini") "firebase_ai" else rawProvider
        val preset = AiProviderPreset.byId(providerId)
        return AppSettings(
            onboardingComplete = prefs.getBoolean("onboarding_complete", false),
            themeMode = AppThemeMode.fromId(prefs.getString("theme_mode", "dark") ?: "dark"),
            activeMode = AppMode.fromId(prefs.getString("active_mode", "jarvis") ?: "jarvis"),
            jarvisScreenStyle = JarvisScreenStyle.fromId(
                prefs.getString("jarvis_screen_style", "arc_reactor") ?: "arc_reactor"
            ),
            providerId = providerId,
            apiKey = prefs.getString("api_key", "") ?: "",
            baseUrl = prefs.getString("base_url", preset.baseUrl) ?: preset.baseUrl,
            model = prefs.getString("model", preset.defaultModel) ?: preset.defaultModel,
            temperature = prefs.getFloat("temperature", 0.4f),
            maxTokens = prefs.getInt("max_tokens", 1024),
            systemPrompt = prefs.getString("system_prompt", AppSettings.DEFAULT_SYSTEM_PROMPT)
                ?: AppSettings.DEFAULT_SYSTEM_PROMPT,
            maxSteps = prefs.getInt("max_steps", 15),
            stepDelayMs = prefs.getInt("step_delay_ms", 400),
            confirmSensitiveActions = prefs.getBoolean("confirm_sensitive", true),
            alwaysOnListening = prefs.getBoolean("always_on_listening", false),
            airGesturesEnabled = prefs.getBoolean("air_gestures_enabled", false),
            sentryModeEnabled = prefs.getBoolean("sentry_mode_enabled", false),
            floatingCopilotEnabled = prefs.getBoolean("floating_copilot_enabled", false),
            proactiveVoiceEnabled = prefs.getBoolean("proactive_voice_enabled", true),
            assistantLanguage = AssistantLanguage.fromId(
                prefs.getString("assistant_language", AssistantLanguage.AUTO.id) ?: AssistantLanguage.AUTO.id
            ),
            neuralSwahiliVoice = prefs.getBoolean("neural_swahili_voice", true),
            voicePreset = VoicePreset.fromId(
                prefs.getString("voice_preset", VoicePreset.RYAN_UK.id) ?: VoicePreset.RYAN_UK.id
            ),
            speechRate = prefs.getFloat("speech_rate", 1.0f),
            speechPitch = prefs.getFloat("speech_pitch", 0.96f),
            cameraGestureActions = prefs.getBoolean("camera_gesture_actions", true),
            personalityArchetype = PersonalityArchetype.fromId(
                prefs.getString("personality_archetype", PersonalityArchetype.CLASSIC_BUTLER.id)
                    ?: PersonalityArchetype.CLASSIC_BUTLER.id
            ),
            formalityLevel = prefs.getFloat("formality_level", 0.72f),
            humorLevel = prefs.getFloat("humor_level", 0.45f),
            emotionalSensing = prefs.getBoolean("emotional_sensing", true),
            userName = prefs.getString("user_name", "Sir") ?: "Sir",
            homeAssistantUrl = prefs.getString("ha_url", "") ?: "",
            homeAssistantToken = prefs.getString("ha_token", "") ?: "",
            commuteOrigin = prefs.getString("commute_origin", "") ?: "",
            commuteDestination = prefs.getString("commute_destination", "") ?: "",
            telegramBotToken = prefs.getString("telegram_bot_token", "") ?: "",
            telegramAllowedChatId = prefs.getString("telegram_allowed_chat_id", "") ?: "",
            telegramEnabled = prefs.getBoolean("telegram_enabled", false),
            codeBlackPinPhrase = prefs.getString("code_black_phrase", "override alpha")
                ?: "override alpha"
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        save(next)
    }

    fun applyProviderPreset(presetId: String) {
        val preset = AiProviderPreset.byId(presetId)
        update {
            it.copy(
                providerId = preset.id,
                baseUrl = if (preset.id == "custom") it.baseUrl else preset.baseUrl,
                model = if (preset.id == "custom") it.model else preset.defaultModel
            )
        }
    }

    private fun save(s: AppSettings) {
        prefs.edit {
            putBoolean("onboarding_complete", s.onboardingComplete)
            putString("theme_mode", s.themeMode.id)
            putString("active_mode", s.activeMode.id)
            putString("jarvis_screen_style", s.jarvisScreenStyle.id)
            putString("provider_id", s.providerId)
            putString("api_key", s.apiKey)
            putString("base_url", s.baseUrl)
            putString("model", s.model)
            putFloat("temperature", s.temperature)
            putInt("max_tokens", s.maxTokens)
            putString("system_prompt", s.systemPrompt)
            putInt("max_steps", s.maxSteps)
            putInt("step_delay_ms", s.stepDelayMs)
            putBoolean("confirm_sensitive", s.confirmSensitiveActions)
            putBoolean("always_on_listening", s.alwaysOnListening)
            putBoolean("air_gestures_enabled", s.airGesturesEnabled)
            putBoolean("sentry_mode_enabled", s.sentryModeEnabled)
            putBoolean("floating_copilot_enabled", s.floatingCopilotEnabled)
            putBoolean("proactive_voice_enabled", s.proactiveVoiceEnabled)
            putString("assistant_language", s.assistantLanguage.id)
            putBoolean("neural_swahili_voice", s.neuralSwahiliVoice)
            putString("voice_preset", s.voicePreset.id)
            putFloat("speech_rate", s.speechRate)
            putFloat("speech_pitch", s.speechPitch)
            putBoolean("camera_gesture_actions", s.cameraGestureActions)
            putString("personality_archetype", s.personalityArchetype.id)
            putFloat("formality_level", s.formalityLevel)
            putFloat("humor_level", s.humorLevel)
            putBoolean("emotional_sensing", s.emotionalSensing)
            putString("user_name", s.userName)
            putString("ha_url", s.homeAssistantUrl)
            putString("ha_token", s.homeAssistantToken)
            putString("commute_origin", s.commuteOrigin)
            putString("commute_destination", s.commuteDestination)
            putString("telegram_bot_token", s.telegramBotToken)
            putString("telegram_allowed_chat_id", s.telegramAllowedChatId)
            putBoolean("telegram_enabled", s.telegramEnabled)
            putString("code_black_phrase", s.codeBlackPinPhrase)
        }
    }
}
