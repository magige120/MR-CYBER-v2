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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.privateagent.private_agent.data.model.AiProviderPreset
import com.privateagent.private_agent.data.store.AppSettings
import com.privateagent.private_agent.ui.components.GlassCard
import com.privateagent.private_agent.ui.components.GlassPill
import com.privateagent.private_agent.ui.components.GlassSliderRow
import com.privateagent.private_agent.ui.components.GlassSwitchRow
import com.privateagent.private_agent.ui.components.LiquidGlassScaffold
import com.privateagent.private_agent.ui.theme.AppThemeMode
import com.privateagent.private_agent.ui.theme.JarvisColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    userEmail: String? = null,
    onBack: () -> Unit,
    onOpenJarvisSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onSelectProvider: (String) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSignOut: () -> Unit = {}
) {
    LiquidGlassScaffold {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopAppBar(
                title = { Text("Settings") },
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
                if (!userEmail.isNullOrBlank()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = JarvisColors.ArcCyan.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Firebase Cloud Sync Active", style = MaterialTheme.typography.titleSmall, color = JarvisColors.Emerald)
                                Text(userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            androidx.compose.material3.OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Text("Sign Out")
                            }
                        }
                    }
                }

                // Quick links to JARVIS Settings & Permissions
                GlassCard(
                    modifier = Modifier.fillMaxWidth().testTag("open_jarvis_settings_card"),
                    borderColor = JarvisColors.ArcCyan.copy(alpha = 0.45f),
                    onClick = onOpenJarvisSettings
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = JarvisColors.ArcCyan, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("J.A.R.V.I.S. Control Suite", style = MaterialTheme.typography.titleMedium)
                            Text("Voice, persona, Hermes evolution, workflows, Sentry & superpowers", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                    }
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth().testTag("open_permissions_card"),
                    borderColor = JarvisColors.Emerald.copy(alpha = 0.45f),
                    onClick = onOpenPermissions
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = JarvisColors.Emerald, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Permissions & Services", style = MaterialTheme.typography.titleMedium)
                            Text("Accessibility, Mic, Notification Listener, Overlay & Usage", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                    }
                }

                // Theme selector
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            GlassPill(
                                label = mode.label,
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // AI Provider
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("AI Provider", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiProviderPreset.presets.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { preset ->
                                    GlassPill(
                                        label = preset.name,
                                        selected = preset.id == settings.providerId,
                                        onClick = { onSelectProvider(preset.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val isFirebaseAi = settings.providerId == "firebase_ai"
                    OutlinedTextField(
                        value = settings.apiKey,
                        onValueChange = { v -> onUpdateSettings { it.copy(apiKey = v) } },
                        label = {
                            Text(if (isFirebaseAi) "API Key (not required for Gemini)" else "API Key")
                        },
                        supportingText = if (isFirebaseAi) {
                            { Text("No API key required for Gemini (Firebase AI).") }
                        } else null,
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("settings_api_key_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = settings.baseUrl,
                        onValueChange = { v -> onUpdateSettings { it.copy(baseUrl = v) } },
                        label = { Text("Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = settings.model,
                        onValueChange = { v -> onUpdateSettings { it.copy(model = v) } },
                        label = { Text("Model") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    GlassSliderRow(
                        title = "Temperature",
                        valueLabel = "%.2f".format(settings.temperature),
                        value = settings.temperature,
                        valueRange = 0f..1.2f,
                        onValueChange = { v -> onUpdateSettings { it.copy(temperature = v) } }
                    )
                    GlassSliderRow(
                        title = "Max Tokens",
                        valueLabel = "${settings.maxTokens}",
                        value = settings.maxTokens.toFloat(),
                        valueRange = 256f..4096f,
                        onValueChange = { v -> onUpdateSettings { it.copy(maxTokens = v.toInt()) } }
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = settings.systemPrompt,
                        onValueChange = { v -> onUpdateSettings { it.copy(systemPrompt = v) } },
                        label = { Text("System Prompt") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Agent Loop
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Agent Automation Loop", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    GlassSliderRow(
                        title = "Max Steps",
                        valueLabel = "${settings.maxSteps}",
                        value = settings.maxSteps.toFloat(),
                        valueRange = 3f..30f,
                        onValueChange = { v -> onUpdateSettings { it.copy(maxSteps = v.toInt()) } }
                    )
                    GlassSliderRow(
                        title = "Step Delay",
                        valueLabel = "${settings.stepDelayMs} ms",
                        value = settings.stepDelayMs.toFloat(),
                        valueRange = 150f..3000f,
                        onValueChange = { v -> onUpdateSettings { it.copy(stepDelayMs = v.toInt()) } }
                    )
                    GlassSwitchRow(
                        title = "Confirm Sensitive Actions",
                        subtitle = "Pause before destructive or message-send gestures",
                        checked = settings.confirmSensitiveActions,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(confirmSensitiveActions = c) } }
                    )
                }

                // Telegram remote bridge config
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Telegram Bridge (Optional)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    GlassSwitchRow(
                        title = "Enable Remote Bridge Config",
                        subtitle = "Store bot credentials for remote command dispatch",
                        checked = settings.telegramEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(telegramEnabled = c) } }
                    )
                    OutlinedTextField(
                        value = settings.telegramBotToken,
                        onValueChange = { v -> onUpdateSettings { it.copy(telegramBotToken = v) } },
                        label = { Text("Bot Token") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.telegramAllowedChatId,
                        onValueChange = { v -> onUpdateSettings { it.copy(telegramAllowedChatId = v) } },
                        label = { Text("Allowed Chat ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
