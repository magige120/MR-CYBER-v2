package com.privateagent.private_agent

import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.core.net.toUri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.privateagent.private_agent.data.model.AppMode
import com.privateagent.private_agent.firebase.JarvisFirestoreRepository
import com.privateagent.private_agent.firebase.configureAppCheck
import com.privateagent.private_agent.firebase.signOutUser
import com.privateagent.private_agent.services.JarvisOverlayService
import com.privateagent.private_agent.services.JarvisViewModel
import com.privateagent.private_agent.ui.dialogs.AirGesturesDialog
import com.privateagent.private_agent.ui.dialogs.AirspaceRadarDialog
import com.privateagent.private_agent.ui.dialogs.ArcReactorChargingDialog
import com.privateagent.private_agent.ui.dialogs.BrainDumpDialog
import com.privateagent.private_agent.ui.dialogs.CalendarDialog
import com.privateagent.private_agent.ui.dialogs.CameraVisionDialog
import com.privateagent.private_agent.ui.dialogs.MultiTaskDialog
import com.privateagent.private_agent.ui.dialogs.NetworkAuditDialog
import com.privateagent.private_agent.ui.dialogs.NotesDialog
import com.privateagent.private_agent.ui.dialogs.OpticalSolverDialog
import com.privateagent.private_agent.ui.dialogs.PolyglotDiplomatDialog
import com.privateagent.private_agent.ui.dialogs.TodoDialog
import com.privateagent.private_agent.ui.screens.AuthScreen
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
    private val summonVoiceCount = mutableIntStateOf(0)
    private val openCameraCount = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        handleSummonIntent(intent)
        enableEdgeToEdge()
        setContent {
            AppRoot(
                summonVoiceCount = summonVoiceCount.intValue,
                openCameraCount = openCameraCount.intValue
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSummonIntent(intent)
    }

    private fun handleSummonIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(JarvisOverlayService.EXTRA_SUMMON_VOICE, false) == true) {
            summonVoiceCount.intValue += 1
            intent.removeExtra(JarvisOverlayService.EXTRA_SUMMON_VOICE)
        }
        if (intent?.getBooleanExtra(JarvisOverlayService.EXTRA_OPEN_CAMERA_VISION, false) == true) {
            openCameraCount.intValue += 1
            intent.removeExtra(JarvisOverlayService.EXTRA_OPEN_CAMERA_VISION)
        }
    }
}

@Composable
private fun AppRoot(summonVoiceCount: Int, openCameraCount: Int) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1450L)
        showSplash = false
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (showSplash) {
        JarvisTheme(forceDark = true) {
            com.privateagent.private_agent.ui.screens.CyberSplashScreen()
        }
    } else if (currentUser == null) {
        JarvisTheme(forceDark = true) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        val uid = currentUser!!.uid
        val email = currentUser!!.email
        key(uid) {
            AuthenticatedJarvisApp(
                uid = uid,
                userEmail = email,
                summonVoiceCount = summonVoiceCount,
                openCameraCount = openCameraCount
            )
        }
    }
}

@Composable
private fun AuthenticatedJarvisApp(
    uid: String,
    userEmail: String?,
    summonVoiceCount: Int,
    openCameraCount: Int
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: JarvisViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                JarvisViewModel(
                    app = app,
                    userId = uid,
                    firestoreRepo = JarvisFirestoreRepository(app)
                )
            }
        }
    )

    val settings by vm.settings.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val todos by vm.todos.collectAsStateWithLifecycle()
    val calendar by vm.calendar.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val workflows by vm.dataRepo.workflows.collectAsStateWithLifecycle()
    val memories by vm.memories.collectAsStateWithLifecycle()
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
    val isBgServiceRunning by vm.isBackgroundServiceRunning.collectAsStateWithLifecycle()
    val decoupledTasks by vm.decoupledTasks.collectAsStateWithLifecycle()
    val polyglotMsgs by vm.polyglotMessages.collectAsStateWithLifecycle()
    val opticalResult by vm.opticalResult.collectAsStateWithLifecycle()
    val radarState by vm.radarState.collectAsStateWithLifecycle()
    val networkAudit by vm.networkAudit.collectAsStateWithLifecycle()
    val swahiliVoiceAvailable by vm.swahiliVoiceAvailable.collectAsStateWithLifecycle()
    val activeSpeechEngine by vm.activeSpeechEngine.collectAsStateWithLifecycle()
    val cameraVisionResult by vm.cameraVisionResult.collectAsStateWithLifecycle()
    val cameraVisionLoading by vm.cameraVisionLoading.collectAsStateWithLifecycle()
    val lastCameraGesture by vm.lastCameraGestureLabel.collectAsStateWithLifecycle()

    var showTodos by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var showBrainDump by remember { mutableStateOf(false) }
    var showMultiTask by remember { mutableStateOf(false) }
    var showPolyglot by remember { mutableStateOf(false) }
    var showOptical by remember { mutableStateOf(false) }
    var showCameraVision by remember { mutableStateOf(false) }
    var showRadar by remember { mutableStateOf(false) }
    var showNetworkAudit by remember { mutableStateOf(false) }

    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.setAppForeground(true)
                Lifecycle.Event.ON_RESUME -> resumeTick += 1
                Lifecycle.Event.ON_STOP -> vm.setAppForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openOverlaySettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri())
            )
        }
    }
    val canDrawOverlaysNow = remember(resumeTick) { vm.hardware.canDrawOverlays() }
    val batteryOptIgnoredNow = remember(resumeTick) { vm.hardware.isBatteryOptimizationIgnored() }
    val floatingActive = settings.floatingCopilotEnabled && isBgServiceRunning

    LaunchedEffect(summonVoiceCount) {
        if (summonVoiceCount > 0) {
            vm.summonVoiceFromBackground()
        }
    }
    LaunchedEffect(openCameraCount) {
        if (openCameraCount > 0) {
            showCameraVision = true
        }
    }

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
                    onOpenCameraVision = { showCameraVision = true },
                    onAnalyzeScreenPopup = { vm.analyzeCurrentScreen(popup = true, speakReply = true) },
                    onToggleAlwaysOn = { vm.toggleAlwaysOnListening() },
                    floatingActive = floatingActive,
                    onToggleFloating = { vm.toggleFloatingCopilot(openOverlaySettings) },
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
                    userEmail = userEmail,
                    onBack = { navController.popBackStack() },
                    onOpenJarvisSettings = { navController.navigate(RouteJarvisSettings) },
                    onOpenPermissions = { navController.navigate(RoutePermissions) },
                    onSelectProvider = { vm.settingsRepo.applyProviderPreset(it) },
                    onUpdateSettings = { vm.settingsRepo.update(it) },
                    onSignOut = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                            onBeforeSignOut = { vm.prepareSignOut() }
                        )
                    }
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
                    onTestVoice = {
                        val isSw = settings.assistantLanguage == com.privateagent.private_agent.data.model.AssistantLanguage.SWAHILI ||
                            settings.voicePreset.languageTag.startsWith("sw")
                        val phrase = if (isSw) {
                            val name = settings.userName.takeIf { it.isNotBlank() && !it.equals("Sir", ignoreCase = true) } ?: "Rafiki"
                            val cal = java.util.Calendar.getInstance()
                            val swTime = com.privateagent.private_agent.services.formatSwahiliTime(
                                cal.get(java.util.Calendar.HOUR_OF_DAY),
                                cal.get(java.util.Calendar.MINUTE)
                            )
                            "Habari $name! Sasa ni $swTime. Mifumo yote inafanya kazi vizuri, na niko tayari kuzungumza nawe kwa Kiswahili fasaha na kilicho wazi."
                        } else {
                            "All systems nominal, ${settings.userName}. Ready for your command."
                        }
                        vm.hardware.speak(phrase, languageHintSwahili = isSw)
                    },
                    onRunWorkflow = { vm.runWorkflow(it) },
                    onToggleWorkflow = { vm.dataRepo.toggleWorkflow(it) },
                    onDeleteMemory = { vm.deleteMemoryFact(it) },
                    onClearMemories = { vm.clearMemories() },
                    onSaveHermes = { s, u, a -> vm.saveHermesDocs(s, u, a) },
                    onEvolveHermes = { vm.evolveHermesSelf() },
                    onResetHermes = {
                        vm.dataRepo.resetHermesDocs()
                        vm.saveHermesDocs(vm.dataRepo.soulMd.value, vm.dataRepo.userMd.value, vm.dataRepo.agentMd.value)
                    },
                    onOpenPolyglot = { showPolyglot = true },
                    onOpenOptical = { showOptical = true },
                    onOpenCameraVision = { showCameraVision = true },
                    onAnalyzeScreenPopup = { vm.analyzeCurrentScreen(popup = true, speakReply = true) },
                    onOpenRadar = { showRadar = true },
                    onOpenNetworkAudit = { showNetworkAudit = true },
                    onOpenCharging = { vm.openChargingOverlay() },
                    onTriggerCodeBlack = { vm.triggerCodeBlack() },
                    onTestDiagnostics = { vm.setStatusBanner(vm.hardware.getDiagnosticsSummary()) },
                    onToggleTorch = {
                        val on = vm.hardware.toggleTorch()
                        vm.setStatusBanner("Flashlight ${if (on) "ON" else "OFF"}.")
                    },
                    swahiliVoiceAvailable = swahiliVoiceAvailable,
                    activeSpeechEngine = activeSpeechEngine,
                    onOpenTtsSettings = { vm.hardware.openTtsSettings() },
                    floatingActive = floatingActive,
                    canDrawOverlays = canDrawOverlaysNow,
                    onToggleFloating = { vm.toggleFloatingCopilot(openOverlaySettings) },
                    onRequestOverlayPermission = openOverlaySettings
                )
            }
            composable<RoutePermissions> {
                PermissionsScreen(
                    isAccessibilityConnected = isA11yConnected,
                    isNotificationListenerConnected = isNotifConnected,
                    isBatteryOptimizationIgnored = batteryOptIgnoredNow,
                    canDrawOverlays = canDrawOverlaysNow,
                    onBack = { navController.popBackStack() }
                )
            }
            composable<RouteSessionDetail> { backStackEntry ->
                val route = backStackEntry.toRoute<RouteSessionDetail>()
                val entry = history.firstOrNull { it.id == route.entryId }
                SessionDetailScreen(entry = entry, onBack = { navController.popBackStack() })
            }
        }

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
                onAdd = { vm.addTodo(it) },
                onToggle = { vm.toggleTodo(it) },
                onDelete = { vm.deleteTodo(it) },
                onDismiss = { showTodos = false }
            )
        }
        if (showCalendar) {
            CalendarDialog(
                items = calendar,
                onAdd = { t, w -> vm.addCalendarEvent(t, w) },
                onDelete = { vm.deleteCalendarEvent(it) },
                onDismiss = { showCalendar = false }
            )
        }
        if (showNotes) {
            NotesDialog(
                items = notes,
                onAdd = { t, b -> vm.addNote(t, b) },
                onDelete = { vm.deleteNote(it) },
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
        if (showCameraVision) {
            CameraVisionDialog(
                language = settings.assistantLanguage,
                isAnalyzing = cameraVisionLoading,
                resultText = cameraVisionResult,
                detectedGestureLabel = lastCameraGesture,
                onAnalyzeFrame = { bmp, mode, q, popUp ->
                    vm.analyzeCameraFrame(bmp, mode, customQuestion = q, popUpOnScreen = popUp, speakReply = true)
                },
                onSeeScreenPopup = { vm.analyzeCurrentScreen(popup = true, speakReply = true) },
                onSpeakResult = { txt -> vm.hardware.speak(txt) },
                onPopUpText = { title, body -> vm.showVisionPopup(title, body) },
                onDismiss = { showCameraVision = false }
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
