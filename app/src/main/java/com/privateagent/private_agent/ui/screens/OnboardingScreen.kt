package com.privateagent.private_agent.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.privateagent.private_agent.R
import com.privateagent.private_agent.data.model.AiProviderPreset
import com.privateagent.private_agent.data.store.AppSettings
import com.privateagent.private_agent.ui.components.GlassCard
import com.privateagent.private_agent.ui.components.GlassPill
import com.privateagent.private_agent.ui.components.LiquidGlassScaffold
import com.privateagent.private_agent.ui.theme.JarvisColors
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    settings: AppSettings,
    isAccessibilityConnected: Boolean,
    onSelectProvider: (String) -> Unit,
    onUpdateApiKey: (String) -> Unit,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { 4 })
    val scope = rememberCoroutineScope()
    var apiKeyDraft by remember(settings.apiKey) { mutableStateOf(settings.apiKey) }

    LiquidGlassScaffold(ambientColor = JarvisColors.ArcCyan, secondaryGlow = JarvisColors.DeepViolet) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "J.A.R.V.I.S. SETUP",
                    style = MaterialTheme.typography.labelMedium,
                    color = JarvisColors.ArcCyan
                )
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("Skip")
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> WelcomePage()
                    1 -> AccessibilityPage(
                        connected = isAccessibilityConnected,
                        onOpenSettings = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            }
                        }
                    )
                    2 -> ProviderPage(
                        selectedId = settings.providerId,
                        apiKey = apiKeyDraft,
                        onSelect = onSelectProvider,
                        onKeyChange = {
                            apiKeyDraft = it
                            onUpdateApiKey(it)
                        }
                    )
                    else -> PrivacyPage()
                }
            }

            // Page indicator dots
            Row(
                modifier = Modifier.padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (idx == pagerState.currentPage) 24.dp else 8.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (idx == pagerState.currentPage) JarvisColors.ArcCyan else JarvisColors.Slate700
                            )
                    )
                }
            }

            Button(
                onClick = {
                    if (pagerState.currentPage < 3) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onComplete()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_next_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = JarvisColors.ArcCyan,
                    contentColor = JarvisColors.Slate950
                )
            ) {
                Text(
                    text = if (pagerState.currentPage < 3) "Continue" else "Launch JARVIS",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.ic_arc_reactor_badge),
            contentDescription = "JARVIS Arc Reactor",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(144.dp).clip(CircleShape)
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Meet J.A.R.V.I.S.",
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Your personal AI assistant combining voice HUD, screen automation, cloud-synced productivity, and device diagnostics.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("• 3 Modes: Agent, Chat, and Hologram HUD", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text("• Built-in Gemini (Firebase AI) plus OpenAI, DeepSeek, or Ollama", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text("• Syncs securely to your Google account with Firebase", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AccessibilityPage(connected: Boolean, onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.AccessibilityNew,
            contentDescription = null,
            tint = if (connected) JarvisColors.Emerald else JarvisColors.ArcCyan,
            modifier = Modifier.size(72.dp)
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Screen Automation",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Optional: Enable the Accessibility Service so Agent mode can read screens, tap buttons, and record macros on your behalf.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier.height(50.dp).testTag("onboarding_accessibility_button")
        ) {
            Text(if (connected) "Accessibility Active ✓" else "Open Accessibility Settings")
        }
    }
}

@Composable
private fun ProviderPage(
    selectedId: String,
    apiKey: String,
    onSelect: (String) -> Unit,
    onKeyChange: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Rounded.Key, contentDescription = null, tint = JarvisColors.ArcCyan, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text("AI Provider", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "Gemini (Firebase AI) works out of the box with no API key. Or bring your own key for OpenAI, DeepSeek, or local Ollama.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AiProviderPreset.presets.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { preset ->
                        GlassPill(
                            label = preset.name,
                            selected = preset.id == selectedId,
                            onClick = { onSelect(preset.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        val keyLabel = when (selectedId) {
            "firebase_ai" -> "API Key (not required for Gemini)"
            "ollama" -> "API Key (optional for Ollama)"
            else -> "API Key"
        }
        OutlinedTextField(
            value = apiKey,
            onValueChange = onKeyChange,
            label = { Text(keyLabel) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().testTag("onboarding_api_key_input")
        )
    }
}

@Composable
private fun PrivacyPage() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Rounded.Security, contentDescription = null, tint = JarvisColors.Emerald, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(20.dp))
        Text("Private by Design", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(10.dp))
        Text(
            "Signed in securely with Google to sync your tasks, notes, and history to your private cloud account. Grant microphone, camera, or notification access only when you want voice, optical, or inbox triage features.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
