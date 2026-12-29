package com.privateagent.private_agent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.privateagent.private_agent.data.model.AssistantLanguage
import com.privateagent.private_agent.data.model.JarvisScreenStyle
import com.privateagent.private_agent.data.model.JarvisWorkflow
import com.privateagent.private_agent.data.model.MemoryFact
import com.privateagent.private_agent.data.model.PersonalityArchetype
import com.privateagent.private_agent.data.model.VoicePreset
import com.privateagent.private_agent.data.store.AppSettings
import com.privateagent.private_agent.ui.components.GlassCard
import com.privateagent.private_agent.ui.components.GlassPill
import com.privateagent.private_agent.ui.components.GlassSliderRow
import com.privateagent.private_agent.ui.components.GlassSwitchRow
import com.privateagent.private_agent.ui.components.LiquidGlassScaffold
import com.privateagent.private_agent.ui.theme.JarvisColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarvisSettingsScreen(
    settings: AppSettings,
    workflows: List<JarvisWorkflow>,
    memories: List<MemoryFact>,
    soulMd: String,
    userMd: String,
    agentMd: String,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onTestVoice: () -> Unit,
    onRunWorkflow: (JarvisWorkflow) -> Unit,
    onToggleWorkflow: (String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearMemories: () -> Unit,
    onSaveHermes: (String, String, String) -> Unit,
    onEvolveHermes: () -> Unit,
    onResetHermes: () -> Unit,
    onOpenPolyglot: () -> Unit,
    onOpenOptical: () -> Unit,
    onOpenCameraVision: () -> Unit,
    onAnalyzeScreenPopup: () -> Unit,
    onOpenRadar: () -> Unit,
    onOpenNetworkAudit: () -> Unit,
    onOpenCharging: () -> Unit,
    onTriggerCodeBlack: () -> Unit,
    onTestDiagnostics: () -> Unit,
    onToggleTorch: () -> Unit,
    swahiliVoiceAvailable: Boolean,
    activeSpeechEngine: String,
    onOpenTtsSettings: () -> Unit,
    floatingActive: Boolean,
    canDrawOverlays: Boolean,
    onToggleFloating: () -> Unit,
    onRequestOverlayPermission: () -> Unit
) {
    var soulDraft by remember(soulMd) { mutableStateOf(soulMd) }
    var userDraft by remember(userMd) { mutableStateOf(userMd) }
    var agentDraft by remember(agentMd) { mutableStateOf(agentMd) }

    LiquidGlassScaffold(ambientColor = JarvisColors.ArcCyan, secondaryGlow = JarvisColors.QuantumViolet) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopAppBar(
                title = { Text("J.A.R.V.I.S. Suite") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // HUD Style & Voice
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("HUD Core & Voice", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JarvisScreenStyle.entries.forEach { st ->
                            GlassPill(
                                label = st.label,
                                selected = settings.jarvisScreenStyle == st,
                                onClick = { onUpdateSettings { it.copy(jarvisScreenStyle = st) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    GlassSwitchRow(
                        title = "Always-On Listening",
                        subtitle = "Hands-free continuous listening when HUD is active",
                        icon = Icons.Rounded.Hearing,
                        checked = settings.alwaysOnListening,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(alwaysOnListening = c) } }
                    )
                    GlassSwitchRow(
                        title = "Background & Floating Pop-Up",
                        subtitle = "Keep JARVIS alive in the background with a draggable bubble over any app",
                        icon = Icons.Rounded.PictureInPictureAlt,
                        checked = floatingActive,
                        onCheckedChange = { onToggleFloating() }
                    )
                    if (!canDrawOverlays) {
                        OutlinedButton(
                            onClick = onRequestOverlayPermission,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                        ) {
                            Text("Allow Display Over Other Apps")
                        }
                    }
                    GlassSwitchRow(
                        title = "Air Gestures (Proximity)",
                        subtitle = "Wave to toggle mic, double-wave to silence, hover for HUD",
                        icon = Icons.Rounded.PanTool,
                        checked = settings.airGesturesEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(airGesturesEnabled = c) } }
                    )
                    GlassSwitchRow(
                        title = "Proactive Voice Briefings",
                        subtitle = "Announce charging telemetry and time-based check-ins",
                        icon = Icons.Rounded.Bolt,
                        checked = settings.proactiveVoiceEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(proactiveVoiceEnabled = c) } }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Language / Lugha (Clear Kiswahili & English)", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistantLanguage.entries.forEach { lang ->
                            GlassPill(
                                label = lang.label,
                                selected = settings.assistantLanguage == lang,
                                onClick = {
                                    onUpdateSettings { cur ->
                                        val nextPreset = if (lang == AssistantLanguage.SWAHILI && !cur.voicePreset.languageTag.startsWith("sw")) {
                                            VoicePreset.SWAHILI_KE
                                        } else cur.voicePreset
                                        cur.copy(assistantLanguage = lang, voicePreset = nextPreset)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    GlassSwitchRow(
                        title = "Neural Swahili Voice (Gemini HD)",
                        subtitle = "Natural East African Kiswahili voice powered by Gemini TTS (falls back to device TTS offline)",
                        icon = Icons.Rounded.RecordVoiceOver,
                        accentColor = JarvisColors.Emerald,
                        checked = settings.neuralSwahiliVoice,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(neuralSwahiliVoice = c) } }
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append("Active voice engine: $activeSpeechEngine. ")
                            if (settings.neuralSwahiliVoice) {
                                append(
                                    if (swahiliVoiceAvailable) "Offline Swahili pack also ready."
                                    else "Offline backup: install Swahili pack in TTS Voices."
                                )
                            } else {
                                append(
                                    if (swahiliVoiceAvailable) "Device Swahili TTS voice ready."
                                    else "Tip: Enable Gemini HD or install Kiswahili in TTS Voices."
                                )
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (settings.neuralSwahiliVoice || swahiliVoiceAvailable) JarvisColors.Emerald else JarvisColors.Warning
                    )
                    Spacer(Modifier.height(6.dp))
                    GlassSwitchRow(
                        title = "Camera Gesture Actions",
                        subtitle = "Open palm silences voice, peace sign toggles flashlight, wave triggers feedback",
                        icon = Icons.Rounded.CameraAlt,
                        checked = settings.cameraGestureActions,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(cameraGestureActions = c) } }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Voice Preset (Android TTS)", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VoicePreset.entries.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { preset ->
                                    GlassPill(
                                        label = preset.label.substringBefore(" ("),
                                        selected = settings.voicePreset == preset,
                                        onClick = { onUpdateSettings { it.copy(voicePreset = preset) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    GlassSliderRow(
                        title = "Speech Rate",
                        valueLabel = "%.2fx".format(settings.speechRate),
                        value = settings.speechRate,
                        valueRange = 0.7f..1.4f,
                        onValueChange = { v -> onUpdateSettings { it.copy(speechRate = v) } }
                    )
                    GlassSliderRow(
                        title = "Speech Pitch",
                        valueLabel = "%.2f".format(settings.speechPitch),
                        value = settings.speechPitch,
                        valueRange = 0.75f..1.25f,
                        onValueChange = { v -> onUpdateSettings { it.copy(speechPitch = v) } }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onTestVoice, modifier = Modifier.weight(1f)) {
                            Text("Test Voice")
                        }
                        OutlinedButton(onClick = onOpenTtsSettings, modifier = Modifier.weight(1f)) {
                            Text("TTS Voices")
                        }
                    }
                }

                // Personality
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Personality & Tone", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.userName,
                        onValueChange = { v -> onUpdateSettings { it.copy(userName = v) } },
                        label = { Text("Preferred Form of Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PersonalityArchetype.entries.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { arch ->
                                    GlassPill(
                                        label = arch.label,
                                        selected = settings.personalityArchetype == arch,
                                        onClick = { onUpdateSettings { it.copy(personalityArchetype = arch) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    GlassSliderRow(
                        title = "Formality",
                        valueLabel = "${(settings.formalityLevel * 100).toInt()}%",
                        value = settings.formalityLevel,
                        valueRange = 0f..1f,
                        onValueChange = { v -> onUpdateSettings { it.copy(formalityLevel = v) } }
                    )
                    GlassSliderRow(
                        title = "Dry Humor",
                        valueLabel = "${(settings.humorLevel * 100).toInt()}%",
                        value = settings.humorLevel,
                        valueRange = 0f..1f,
                        onValueChange = { v -> onUpdateSettings { it.copy(humorLevel = v) } }
                    )
                    GlassSwitchRow(
                        title = "Emotional Sensing",
                        subtitle = "Infer user tone from prompts and display in HUD",
                        checked = settings.emotionalSensing,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(emotionalSensing = c) } }
                    )
                }

                // Stark Superpowers
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Stark Superpowers", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill("Camera Vision", icon = Icons.Rounded.CameraAlt, onClick = onOpenCameraVision, modifier = Modifier.weight(1f))
                        GlassPill("See Screen", icon = Icons.Rounded.ScreenshotMonitor, onClick = onAnalyzeScreenPopup, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill("Polyglot", icon = Icons.Rounded.Translate, onClick = onOpenPolyglot, modifier = Modifier.weight(1f))
                        GlassPill("Optical", icon = Icons.Rounded.CenterFocusStrong, onClick = onOpenOptical, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill("Airspace", icon = Icons.Rounded.Radar, onClick = onOpenRadar, modifier = Modifier.weight(1f))
                        GlassPill("Net Audit", icon = Icons.Rounded.NetworkCheck, onClick = onOpenNetworkAudit, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill("Arc Charge", icon = Icons.Rounded.BatteryChargingFull, onClick = onOpenCharging, modifier = Modifier.weight(1f))
                        GlassPill("Diagnostics", icon = Icons.Rounded.Bolt, onClick = onTestDiagnostics, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill("Toggle Torch", onClick = onToggleTorch, modifier = Modifier.weight(1f))
                        GlassPill(
                            "Code Black",
                            icon = Icons.Rounded.Security,
                            accentColor = JarvisColors.Crimson,
                            selected = true,
                            onClick = onTriggerCodeBlack,
                            modifier = Modifier.weight(1f).testTag("trigger_code_black_button")
                        )
                    }
                }

                // Security / Sentry
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Sentry Watchdog", style = MaterialTheme.typography.titleMedium)
                    GlassSwitchRow(
                        title = "Motion Sentry Mode",
                        subtitle = "Monitors accelerometer impulses and triggers Code Black",
                        icon = Icons.Rounded.Security,
                        accentColor = JarvisColors.CrimsonSoft,
                        checked = settings.sentryModeEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(sentryModeEnabled = c) } }
                    )
                    OutlinedTextField(
                        value = settings.codeBlackPinPhrase,
                        onValueChange = { v -> onUpdateSettings { it.copy(codeBlackPinPhrase = v) } },
                        label = { Text("Voice Disarm Passphrase") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Workflows
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Hermes Workflows", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    workflows.forEach { wf ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(wf.name, style = MaterialTheme.typography.titleSmall)
                                Text("\"${wf.triggerPhrase}\" — ${wf.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(onClick = { onRunWorkflow(wf) }) {
                                Text("Run")
                            }
                        }
                    }
                }

                // Smart Home
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Smart Home (Home Assistant)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.homeAssistantUrl,
                        onValueChange = { v -> onUpdateSettings { it.copy(homeAssistantUrl = v) } },
                        label = { Text("Instance URL (e.g. http://homeassistant.local:8123)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.homeAssistantToken,
                        onValueChange = { v -> onUpdateSettings { it.copy(homeAssistantToken = v) } },
                        label = { Text("Long-Lived Access Token") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Memory Governance
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Long-Term Memory (${memories.size})", style = MaterialTheme.typography.titleMedium)
                        if (memories.isNotEmpty()) {
                            OutlinedButton(onClick = onClearMemories) { Text("Clear") }
                        }
                    }
                    if (memories.isEmpty()) {
                        Text("Say \"Remember ...\" in chat or HUD to store facts locally.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        memories.forEach { fact ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("• ${fact.fact}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDeleteMemory(fact.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete memory")
                                }
                            }
                        }
                    }
                }

                // Hermes Self-Evolution Markdown
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Hermes Evolution Documents", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = soulDraft, onValueChange = { soulDraft = it }, label = { Text("SOUL.md") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = userDraft, onValueChange = { userDraft = it }, label = { Text("USER.md") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = agentDraft, onValueChange = { agentDraft = it }, label = { Text("AGENT.md") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSaveHermes(soulDraft, userDraft, agentDraft) }, modifier = Modifier.weight(1f)) {
                            Text("Save Docs")
                        }
                        OutlinedButton(onClick = onEvolveHermes, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                            Text(" Evolve")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = onResetHermes, modifier = Modifier.fillMaxWidth()) {
                        Text("Reset to Defaults")
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
