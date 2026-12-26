package com.privateagent.private_agent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.privateagent.private_agent.data.model.AppMode
import com.privateagent.private_agent.services.JarvisViewModel
import com.privateagent.private_agent.ui.dialogs.AirGesturesDialog
import com.privateagent.private_agent.ui.dialogs.AirspaceRadarDialog
import com.privateagent.private_agent.ui.dialogs.ArcReactorChargingDialog
import com.privateagent.private_agent.ui.dialogs.BrainDumpDialog
import com.privateagent.private_agent.ui.dialogs.CalendarDialog
import com.privateagent.private_agent.ui.dialogs.MultiTaskDialog
import com.privateagent.private_agent.ui.dialogs.NetworkAuditDialog
import com.privateagent.private_agent.ui.dialogs.NotesDialog
import com.privateagent.private_agent.ui.dialogs.OpticalSolverDialog
import com.privateagent.private_agent.ui.dialogs.PolyglotDiplomatDialog
import com.privateagent.private_agent.ui.dialogs.TodoDialog
import com.privateagent.private_agent.ui.screens.CodeBlackScreen
import com.privateagent.private_agent.ui.screens.HomeScreen
import com.privateagent.private_agent.ui.screens.JarvisSettingsScreen
import com.privateagent.private_agent.ui.screens.OnboardingScreen
import com.privateagent.private_agent.ui.screens.PermissionsScreen
import com.privateagent.private_agent.ui.screens.SessionDetailScreen
import com.privateagent.private_agent.ui.screens.SettingsScreen
import com.privateagent.private_agent.ui.theme.JarvisTheme
import kotlinx.serialization.Serializable

@Serializable data object RouteOnboarding
@Serializable data object RouteHome
@Serializable data object RouteSettings
@Serializable data object RouteJarvisSettings
@Serializable data object RoutePermissions
@Serializable data class RouteSessionDetail(val entryId: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvisApp()
        }
    }
}

@Composable
private fun JarvisApp(vm: JarvisViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val history by vm.dataRepo.history.collectAsStateWithLifecycle()
    val todos by vm.dataRepo.todos.collectAsStateWithLifecycle()
    val calendar by vm.dataRepo.calendar.collectAsStateWithLifecycle()
    val notes by vm.dataRepo.notes.collectAsStateWithLifecycle()
    val workflows by vm.dataRepo.workflows.collectAsStateWithLifecycle()
    val memories by vm.dataRepo.memories.collectAsStateWithLifecycle()
    val soulMd by vm.dataRepo.soulMd.collectAsStateWithLifecycle()
    val userMd by vm.dataRepo.userMd.collectAsStateWithLifecycle()
    val agentMd by vm.dataRepo.agentMd.collectAsStateWithLifecycle()
    val visualState by vm.visualState.collectAsStateWithLifecycle()
    val soundLevel by vm.soundLevel.collectAsStateWithLifecycle()
    val jarvisCaption by vm.jarvisCaption.collectAsStateWithLifecycle()
    val partialTranscript by vm.partialTranscript.collectAsStateWithLifecycle()
    val emotion by vm.detectedEmotion.collectAsStateWithLifecycle()
    val isListening by vm.isListening.collectAsStateWithLifecycle()
    val isTaskRunning by vm.isTaskRunning.collectAsStateWithLifecycle()
    val activeTaskStatus by vm.activeTaskStatus.collectAsStateWithLifecycle()
    val isA11yConnected by vm.isAccessibilityConnected.collectAsStateWithLifecycle()
    val isNotifConnected by vm.isNotificationListenerConnected.collectAsStateWithLifecycle()
    val proactive by vm.proactiveSuggestion.collectAsStateWithLifecycle()
    val banner by vm.statusBanner.collectAsStateWithLifecycle()
    val codeBlackActive by vm.codeBlackActive.collectAsStateWithLifecycle()
    val showCharging by vm.showChargingOverlay.collectAsStateWithLifecycle()
    val showAirHud by vm.showAirGesturesHud.collectAsStateWithLifecycle()
    val telemetry by vm.chargingTelemetry.collectAsStateWithLifecycle()
    val lastGesture by vm.lastAirGesture.collectAsStateWithLifecycle()
    val sentryCount by vm.sentryAlertCount.collectAsStateWithLifecycle()
    val decoupledTasks by vm.decoupledTasks.collectAsStateWithLifecycle()
    val polyglotMsgs by vm.polyglotMessages.collectAsStateWithLifecycle()
    val opticalResult by vm.opticalResult.collectAsStateWithLifecycle()
    val radarState by vm.radarState.collectAsStateWithLifecycle()
    val networkAudit by vm.networkAudit.collectAsStateWithLifecycle()

    var showTodos by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var showBrainDump by remember { mutableStateOf(false) }
    var showMultiTask by remember { mutableStateOf(false) }
    var showPolyglot by remember { mutableStateOf(false) }
    var showOptical by remember { mutableStateOf(false) }
    var showRadar by remember { mutableStateOf(false) }
    var showNetworkAudit by remember { mutableStateOf(false) }

    val navController = rememberNavController()
    val startDestination: Any = if (settings.onboardingComplete) RouteHome else RouteOnboarding

    JarvisTheme(
        themeMode = settings.themeMode,
        forceDark = codeBlackActive || settings.activeMode == AppMode.JARVIS
    ) {
        if (codeBlackActive) {
            CodeBlackScreen(
                tamperCount = sentryCount,
                onVoiceDisarm = { vm.hardware.startListening() },
                onDisarm = { vm.disarmCodeBlack() }
            )
            return@JarvisTheme
        }

        NavHost(navController = navController, startDestination = startDestination) {
            composable<RouteOnboarding> {
                OnboardingScreen(
                    settings = settings,
                    isAccessibilityConnected = isA11yConnected,
                    onSelectProvider = { vm.settingsRepo.applyProviderPreset(it) },
                    onUpdateApiKey = { key -> vm.settingsRepo.update { it.copy(apiKey = key) } },
                    onComplete = {
                        vm.settingsRepo.update { it.copy(onboardingComplete = true) }
                        navController.navigate(RouteHome) {
                            popUpTo(RouteOnboarding) { inclusive = true }
                        }
                    }
                )
            }
            composable<RouteHome> {
                HomeScreen(
                    settings = settings,
                    messages = messages,
                    history = history,
                    visualState = visualState,
                    soundLevel = soundLevel,
                    jarvisCaption = jarvisCaption,
                    partialTranscript = partialTranscript,
                    emotion = emotion,
                    isListening = isListening,
                    isTaskRunning = isTaskRunning,
                    activeTaskStatus = activeTaskStatus,
                    isAccessibilityConnected = isA11yConnected,
                    proactiveSuggestion = proactive,
                    statusBanner = banner,
                    onModeSelected = { vm.setMode(it) },
                    onSubmitPrompt = { vm.submitPrompt(it, speakReply = settings.activeMode == AppMode.JARVIS) },
                    onToggleVoice = { vm.toggleVoiceInput() },
                    onStopTask = { vm.stopActiveTask() },
                    onNewChat = { vm.startNewSession() },
                    onOpenSettings = { navController.navigate(RouteSettings) },
                    onOpenSession = { id -> navController.navigate(RouteSessionDetail(id)) },
                    onOpenTodos = { showTodos = true },
                    onOpenCalendar = { showCalendar = true },
                    onOpenNotes = { showNotes = true },
                    onOpenBrainDump = { showBrainDump = true },
                    onOpenMultiTask = { showMultiTask = true },
                    onToggleAlwaysOn = {
                        vm.settingsRepo.update { it.copy(alwaysOnListening = !it.alwaysOnListening) }
                        if (!settings.alwaysOnListening) vm.toggleVoiceInput()
                    },
                    onSelfEvolve = { vm.evolveHermesSelf() },
                    onToggleAirGestures = {
                        vm.settingsRepo.update { it.copy(airGesturesEnabled = !it.airGesturesEnabled) }
                        vm.setAirGesturesHudVisible(true)
                    },
                    onToggleJarvisStyle = { vm.toggleJarvisStyle() },
                    onToggleMacro = { vm.toggleMacroRecording() },
                    onDismissProactive = { vm.dismissProactiveSuggestion() },
                    onDismissBanner = { vm.dismissBanner() }
                )
            }
            composable<RouteSettings> {
                SettingsScreen(
                    settings = settings,
                    onBack = { navController.popBackStack() },
                    onOpenJarvisSettings = { navController.navigate(RouteJarvisSettings) },
                    onOpenPermissions = { navController.navigate(RoutePermissions) },
                    onSelectProvider = { vm.settingsRepo.applyProviderPreset(it) },
                    onUpdateSettings = { vm.settingsRepo.update(it) }
                )
            }
            composable<RouteJarvisSettings> {
                JarvisSettingsScreen(
                    settings = settings,
                    workflows = workflows,
                    memories = memories,
                    soulMd = soulMd,
                    userMd = userMd,
                    agentMd = agentMd,
                    onBack = { navController.popBackStack() },
                    onUpdateSettings = { vm.settingsRepo.update(it) },
                    onTestVoice = { vm.hardware.speak("All systems nominal, ${settings.userName}. Ready for your command.") },
                    onRunWorkflow = { vm.runWorkflow(it) },
                    onToggleWorkflow = { vm.dataRepo.toggleWorkflow(it) },
                    onDeleteMemory = { vm.dataRepo.deleteMemoryFact(it) },
                    onClearMemories = { vm.dataRepo.clearMemories() },
                    onSaveHermes = { s, u, a ->
                        vm.dataRepo.updateHermesDocs(s, u, a)
                        vm.setStatusBanner("Hermes evolution docs saved.")
                    },
                    onEvolveHermes = { vm.evolveHermesSelf() },
                    onResetHermes = { vm.dataRepo.resetHermesDocs() },
                    onOpenPolyglot = { showPolyglot = true },
                    onOpenOptical = { showOptical = true },
                    onOpenRadar = { showRadar = true },
                    onOpenNetworkAudit = { showNetworkAudit = true },
                    onOpenCharging = { vm.openChargingOverlay() },
                    onTriggerCodeBlack = { vm.triggerCodeBlack() },
                    onTestDiagnostics = { vm.setStatusBanner(vm.hardware.getDiagnosticsSummary()) },
                    onToggleTorch = {
                        val on = vm.hardware.toggleTorch()
                        vm.setStatusBanner("Flashlight ${if (on) "ON" else "OFF"}.")
                    }
                )
            }
            composable<RoutePermissions> {
                PermissionsScreen(
                    isAccessibilityConnected = isA11yConnected,
                    isNotificationListenerConnected = isNotifConnected,
                    isBatteryOptimizationIgnored = vm.hardware.isBatteryOptimizationIgnored(),
                    canDrawOverlays = vm.hardware.canDrawOverlays(),
                    onBack = { navController.popBackStack() }
                )
            }
            composable<RouteSessionDetail> { backStackEntry ->
                val route = backStackEntry.toRoute<RouteSessionDetail>()
                val entry = history.firstOrNull { it.id == route.entryId }
                SessionDetailScreen(entry = entry, onBack = { navController.popBackStack() })
            }
        }

        // Global Dialogs & Overlays
        if (showCharging) {
            ArcReactorChargingDialog(telemetry = telemetry, onDismiss = { vm.dismissChargingOverlay() })
        }
        if (showAirHud) {
            AirGesturesDialog(
                lastGesture = lastGesture,
                enabled = settings.airGesturesEnabled,
                onToggle = { enabled -> vm.settingsRepo.update { it.copy(airGesturesEnabled = enabled) } },
                onDismiss = { vm.setAirGesturesHudVisible(false) }
            )
        }
        if (showTodos) {
            TodoDialog(
                items = todos,
                onAdd = { vm.dataRepo.addTodo(it) },
                onToggle = { vm.dataRepo.toggleTodo(it) },
                onDelete = { vm.dataRepo.deleteTodo(it) },
                onDismiss = { showTodos = false }
            )
        }
        if (showCalendar) {
            CalendarDialog(
                items = calendar,
                onAdd = { t, w -> vm.dataRepo.addCalendarItem(t, w) },
                onDelete = { vm.dataRepo.deleteCalendarItem(it) },
                onDismiss = { showCalendar = false }
            )
        }
        if (showNotes) {
            NotesDialog(
                items = notes,
                onAdd = { t, b -> vm.dataRepo.addNote(t, b) },
                onDelete = { vm.dataRepo.deleteNote(it) },
                onDismiss = { showNotes = false }
            )
        }
        if (showBrainDump) {
            BrainDumpDialog(onProcess = { vm.runBrainDump(it) }, onDismiss = { showBrainDump = false })
        }
        if (showMultiTask) {
            MultiTaskDialog(
                tasks = decoupledTasks,
                onDispatch = { vm.runMultiTaskDecoupler(it) },
                onDismiss = { showMultiTask = false }
            )
        }
        if (showPolyglot) {
            PolyglotDiplomatDialog(
                messages = polyglotMsgs,
                onTranslate = { txt, from, to -> vm.translateText(txt, from, to) },
                onDismiss = { showPolyglot = false }
            )
        }
        if (showOptical) {
            OpticalSolverDialog(
                result = opticalResult,
                onSolve = { mode, txt -> vm.solveOpticalProblem(mode, txt) },
                onDismiss = { showOptical = false }
            )
        }
        if (showRadar) {
            AirspaceRadarDialog(
                scan = radarState,
                onScan = { vm.scanAirspace() },
                onDismiss = { showRadar = false }
            )
        }
        if (showNetworkAudit) {
            NetworkAuditDialog(
                report = networkAudit,
                onScan = { vm.runNetworkAudit() },
                onDismiss = { showNetworkAudit = false }
            )
        }
    }
}
