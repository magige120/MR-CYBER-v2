package com.privateagent.private_agent.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.privateagent.private_agent.R
import com.privateagent.private_agent.data.model.AppMode
import com.privateagent.private_agent.data.model.AssistantLanguage
import com.privateagent.private_agent.data.model.ChatMessage
import com.privateagent.private_agent.data.model.DetectedEmotion
import com.privateagent.private_agent.data.model.JarvisVisualState
import com.privateagent.private_agent.data.model.ProactiveSuggestion
import com.privateagent.private_agent.data.model.TaskHistoryEntry
import com.privateagent.private_agent.data.store.AppSettings
import com.privateagent.private_agent.ui.components.ChatBubble
import com.privateagent.private_agent.ui.components.CyberBrandWordmark
import com.privateagent.private_agent.ui.components.GlassCard
import com.privateagent.private_agent.ui.components.GlassPill
import com.privateagent.private_agent.ui.components.JarvisHudComposable
import com.privateagent.private_agent.ui.components.LiquidGlassModeSwitcher
import com.privateagent.private_agent.ui.components.LiquidGlassScaffold
import com.privateagent.private_agent.ui.components.ServiceStatusDot
import com.privateagent.private_agent.ui.theme.JarvisColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    settings: AppSettings,
    messages: List<ChatMessage>,
    history: List<TaskHistoryEntry>,
    visualState: JarvisVisualState,
    soundLevel: Float,
    jarvisCaption: String,
    partialTranscript: String,
    emotion: DetectedEmotion,
    isListening: Boolean,
    isTaskRunning: Boolean,
    activeTaskStatus: String?,
    isAccessibilityConnected: Boolean,
    proactiveSuggestion: ProactiveSuggestion?,
    statusBanner: String?,
    onModeSelected: (AppMode) -> Unit,
    onSubmitPrompt: (String) -> Unit,
    onToggleVoice: () -> Unit,
    onStopTask: () -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenTodos: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenBrainDump: () -> Unit,
    onOpenMultiTask: () -> Unit,
    onOpenCameraVision: () -> Unit,
    onAnalyzeScreenPopup: () -> Unit,
    onToggleAlwaysOn: () -> Unit,
    floatingActive: Boolean,
    onToggleFloating: () -> Unit,
    onSelfEvolve: () -> Unit,
    onToggleAirGestures: () -> Unit,
    onToggleJarvisStyle: () -> Unit,
    onToggleMacro: () -> Unit,
    onDismissProactive: () -> Unit,
    onDismissBanner: () -> Unit
) {
    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleVoice()
    }

    val alwaysOnPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleAlwaysOn()
    }

    val safeToggleVoice = {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) onToggleVoice() else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val safeToggleAlwaysOn = {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (settings.alwaysOnListening || hasPerm) {
            onToggleAlwaysOn()
        } else {
            alwaysOnPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.size - 1)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(16.dp).statusBarsPadding()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.ic_arc_reactor_badge),
                            contentDescription = "JARVIS logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp).clip(CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("J.A.R.V.I.S.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Private Agent v1.1.0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    NavigationDrawerItem(
                        label = { Text("New Chat") },
                        selected = false,
                        icon = { Icon(Icons.Rounded.AddComment, null) },
                        onClick = { onNewChat(); scope.launch { drawerState.close() } }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text("PRODUCTIVITY SUITE", style = MaterialTheme.typography.labelSmall, color = JarvisColors.ArcCyan, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))
                    NavigationDrawerItem(
                        label = { Text("Tasks & To-Do") },
                        selected = false,
                        icon = { Icon(Icons.Rounded.CheckCircleOutline, null) },
                        onClick = { scope.launch { drawerState.close() }; onOpenTodos() }
                    )
                    NavigationDrawerItem(
                        label = { Text("Calendar & Schedule") },
                        selected = false,
                        icon = { Icon(Icons.Rounded.CalendarMonth, null) },
                        onClick = { scope.launch { drawerState.close() }; onOpenCalendar() }
                    )
                    NavigationDrawerItem(
                        label = { Text("Notes & Knowledge Base") },
                        selected = false,
                        icon = { Icon(Icons.Rounded.Notes, null) },
                        onClick = { scope.launch { drawerState.close() }; onOpenNotes() }
                    )
                    NavigationDrawerItem(
                        label = { Text("Multi-Task Decoupler") },
                        selected = false,
                        icon = { Icon(Icons.Rounded.CallSplit, null) },
                        onClick = { scope.launch { drawerState.close() }; onOpenMultiTask() }
                    )
                    NavigationDrawerItem(
                        label = { Text("Camera Vision (Gestures)") },
                        selected = false,
                        icon = { Icon(Icons.Rounded.CameraAlt, null) },
                        onClick = { scope.launch { drawerState.close() }; onOpenCameraVision() }
                    )
                    NavigationDrawerItem(
                        label = { Text("See Screen (Pop-Up)") },
                        selected = false,
                        icon = { Icon(Icons.Rounded.ScreenshotMonitor, null) },
                        onClick = { scope.launch { drawerState.close() }; onAnalyzeScreenPopup() }
                    )
                    if (history.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Text("RECENT SESSIONS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))
                        history.take(8).forEach { entry ->
                            NavigationDrawerItem(
                                label = {
                                    Text(entry.prompt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    onOpenSession(entry.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    ) {
        val isJarvisMode = settings.activeMode == AppMode.JARVIS
        LiquidGlassScaffold(pureBlack = isJarvisMode) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CyberBrandWordmark(
                                primaryText = "JARVIS",
                                versionText = "V1",
                                fontSize = 18.sp,
                                showArcs = false
                            )
                            Spacer(Modifier.width(8.dp))
                            ServiceStatusDot(active = isAccessibilityConnected)
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("open_drawer_button")
                        ) {
                            Icon(Icons.Rounded.Menu, contentDescription = stringResource(R.string.cd_open_drawer))
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onOpenCameraVision,
                            modifier = Modifier.testTag("open_camera_vision_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Open Camera Vision Plugin",
                                tint = JarvisColors.ArcCyan
                            )
                        }
                        IconButton(
                            onClick = onToggleFloating,
                            modifier = Modifier.testTag("toggle_floating_popup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Toggle background floating pop-up",
                                tint = if (floatingActive) JarvisColors.ArcCyan else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onOpenBrainDump,
                            modifier = Modifier.testTag("open_brain_dump_button")
                        ) {
                            Icon(Icons.Rounded.Psychology, contentDescription = "Brain Dump")
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.cd_open_settings))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )

                // Mode Switcher
                LiquidGlassModeSwitcher(
                    selectedMode = settings.activeMode,
                    onModeSelected = onModeSelected,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )

                // Status / toast banner
                if (!statusBanner.isNullOrBlank()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        borderColor = JarvisColors.ArcCyan.copy(alpha = 0.5f),
                        padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(statusBanner, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = onDismissBanner) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Accessibility reminder when in AGENT mode
                if (settings.activeMode == AppMode.AGENT && !isAccessibilityConnected) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        borderColor = JarvisColors.Warning.copy(alpha = 0.6f),
                        padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
                    ) {
                        Text(
                            "Accessibility Service off — tap to enable screen automation (falling back to Chat replies).",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisColors.Warning
                        )
                    }
                }

                // Proactive suggestion card
                if (proactiveSuggestion != null && !isJarvisMode) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        borderColor = JarvisColors.Emerald.copy(alpha = 0.45f),
                        padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proactiveSuggestion.title, style = MaterialTheme.typography.titleSmall, color = JarvisColors.Emerald)
                                Text(proactiveSuggestion.subtitle, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = {
                                onSubmitPrompt(proactiveSuggestion.promptToRun)
                                onDismissProactive()
                            }) { Text("Run") }
                        }
                    }
                }

                if (isJarvisMode) {
                    JarvisHudComposable(
                        style = settings.jarvisScreenStyle,
                        visualState = visualState,
                        soundLevel = soundLevel,
                        caption = jarvisCaption,
                        partialTranscript = partialTranscript,
                        emotion = emotion,
                        alwaysOn = settings.alwaysOnListening,
                        floatingActive = floatingActive,
                        airGestures = settings.airGesturesEnabled,
                        macroRecording = settings.macroRecording,
                        onTapCore = safeToggleVoice,
                        onToggleAlwaysOn = safeToggleAlwaysOn,
                        onToggleFloating = onToggleFloating,
                        onOpenMultiTask = onOpenMultiTask,
                        onSelfEvolve = onSelfEvolve,
                        onToggleAirGestures = onToggleAirGestures,
                        onToggleStyle = onToggleJarvisStyle,
                        onToggleMacro = onToggleMacro,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    // Chat / Agent Transcript
                    if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (settings.activeMode == AppMode.AGENT) "Agent Ready" else "Private Chat",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (settings.activeMode == AppMode.AGENT) {
                                    "Ask JARVIS to automate tasks, launch apps, run diagnostics, or manage to-dos."
                                } else {
                                    "Conversational replies with streaming tokens and on-device memory."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(18.dp))
                            val chips = if (settings.assistantLanguage == AssistantLanguage.SWAHILI) {
                                listOf(
                                    "Habari JARVIS",
                                    "Soma skrini",
                                    "Angalia betri",
                                    "Washa tochi"
                                )
                            } else {
                                listOf(
                                    "Run diagnostics",
                                    "See screen",
                                    "Habari JARVIS",
                                    "Check battery"
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                chips.chunked(2).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { chip ->
                                            GlassPill(
                                                label = chip,
                                                onClick = { onSubmitPrompt(chip) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                ChatBubble(msg)
                            }
                        }
                    }
                }

                // Active task indicator
                if (isTaskRunning && !activeTaskStatus.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(activeTaskStatus, style = MaterialTheme.typography.labelMedium, color = JarvisColors.ArcCyan)
                        TextButton(onClick = onStopTask) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Stop")
                        }
                    }
                }

                // Glass Input Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isListening) JarvisColors.Emerald.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, if (isListening) JarvisColors.Emerald else MaterialTheme.colorScheme.outline)
                    ) {
                        IconButton(
                            onClick = safeToggleVoice,
                            modifier = Modifier.testTag("home_mic_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.cd_voice_input),
                                tint = if (isListening) JarvisColors.Emerald else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(if (isJarvisMode) "Type or tap core to speak…" else "Ask JARVIS…")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JarvisColors.ArcCyan,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        ),
                        modifier = Modifier.weight(1f).testTag("home_prompt_input")
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (isTaskRunning) JarvisColors.Danger else JarvisColors.ArcCyan
                    ) {
                        IconButton(
                            onClick = {
                                if (isTaskRunning) onStopTask()
                                else if (inputText.isNotBlank()) {
                                    onSubmitPrompt(inputText)
                                    inputText = ""
                                }
                            },
                            modifier = Modifier.testTag("home_send_button")
                        ) {
                            Icon(
                                imageVector = if (isTaskRunning) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(if (isTaskRunning) R.string.cd_stop_task else R.string.cd_send_message),
                                tint = if (isTaskRunning) Color.White else JarvisColors.Slate950
                            )
                        }
                    }
                }
            }
        }
    }
}
