package com.privateagent.private_agent.ui.dialogs

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.privateagent.private_agent.data.model.AssistantLanguage
import com.privateagent.private_agent.data.model.VisionMode
import com.privateagent.private_agent.services.CameraVisionController
import com.privateagent.private_agent.ui.components.GlassCard
import com.privateagent.private_agent.ui.components.GlassPill
import com.privateagent.private_agent.ui.components.StatusChip
import com.privateagent.private_agent.ui.theme.JarvisColors
import kotlinx.coroutines.delay

@Composable
fun CameraVisionDialog(
    language: AssistantLanguage,
    isAnalyzing: Boolean,
    resultText: String?,
    detectedGestureLabel: String?,
    onAnalyzeFrame: (bitmap: Bitmap, mode: VisionMode, question: String, popUp: Boolean) -> Unit,
    onSeeScreenPopup: () -> Unit,
    onSpeakResult: (String) -> Unit,
    onPopUpText: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isSwahili = language == AssistantLanguage.SWAHILI
    val controller = remember { CameraVisionController(context) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var selectedMode by remember { mutableStateOf(VisionMode.GESTURE) }
    var useFront by remember { mutableStateOf(true) }
    var torchOn by remember { mutableStateOf(false) }
    var autoWatch by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf("") }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            cameraError = null
            textureViewRef?.let { tv ->
                if (tv.isAvailable) {
                    controller.startPreview(tv, frontCamera = useFront) { err -> cameraError = err }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.release()
        }
    }

    LaunchedEffect(autoWatch, hasCameraPermission, selectedMode, isAnalyzing) {
        if (!autoWatch || !hasCameraPermission) return@LaunchedEffect
        while (autoWatch && hasCameraPermission) {
            delay(3600L)
            if (!isAnalyzing) {
                val frame = controller.captureFrame(maxDim = 640)
                if (frame != null) {
                    onAnalyzeFrame(frame, selectedMode, question, false)
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .heightIn(max = 780.dp),
            shape = RoundedCornerShape(24.dp),
            color = JarvisColors.Slate950,
            border = BorderStroke(1.dp, JarvisColors.ArcCyan.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = JarvisColors.ArcCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isSwahili) "Kamera ya Maono (Plugin)" else "Camera Vision Plugin",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = if (isSwahili) "Ishara za mikono, vitu & skrini" else "Hand gestures, objects, text & screen",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("camera_vision_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Camera Vision")
                    }
                }

                // Live Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black)
                        .border(1.2.dp, JarvisColors.ArcCyan.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasCameraPermission) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                TextureView(ctx).apply {
                                    textureViewRef = this
                                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                        override fun onSurfaceTextureAvailable(
                                            surface: SurfaceTexture,
                                            width: Int,
                                            height: Int
                                        ) {
                                            cameraError = null
                                            controller.startPreview(this@apply, frontCamera = useFront) { err ->
                                                cameraError = err
                                            }
                                        }

                                        override fun onSurfaceTextureSizeChanged(
                                            surface: SurfaceTexture,
                                            width: Int,
                                            height: Int
                                        ) = Unit

                                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                            controller.release()
                                            return true
                                        }

                                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                                    }
                                }
                            }
                        )

                        // Corner reticle hint
                        Box(
                            modifier = Modifier
                                .size(140.dp)
                                .border(
                                    width = 1.5.dp,
                                    color = if (isAnalyzing) JarvisColors.Emerald else JarvisColors.ArcCyan.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(22.dp)
                                )
                        )

                        // Overlay lens & flash buttons
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!useFront) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.55f)
                                ) {
                                    IconButton(
                                        onClick = { torchOn = controller.toggleTorch() },
                                        modifier = Modifier.testTag("camera_vision_torch_button")
                                    ) {
                                        Icon(
                                            imageVector = if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                            contentDescription = "Toggle flashlight",
                                            tint = if (torchOn) JarvisColors.SolarGold else Color.White
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.55f)
                            ) {
                                IconButton(
                                    onClick = {
                                        useFront = !useFront
                                        torchOn = false
                                        textureViewRef?.let { tv ->
                                            controller.switchLens(tv) { err -> cameraError = err }
                                        }
                                    },
                                    modifier = Modifier.testTag("camera_vision_switch_lens_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Cameraswitch,
                                        contentDescription = "Switch front or rear camera",
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        if (!detectedGestureLabel.isNullOrBlank()) {
                            Box(modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) {
                                StatusChip(detectedGestureLabel, JarvisColors.Emerald)
                            }
                        }

                        if (isAnalyzing) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.72f),
                                modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = JarvisColors.ArcCyan
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isSwahili) "JARVIS anaangalia…" else "JARVIS is analyzing…",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = JarvisColors.ArcCyan
                                    )
                                }
                            }
                        }

                        if (!cameraError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = JarvisColors.Danger.copy(alpha = 0.85f),
                                modifier = Modifier.align(Alignment.Center).padding(16.dp)
                            ) {
                                Text(
                                    text = cameraError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = JarvisColors.ArcCyan,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (isSwahili) {
                                    "Ruhusu kamera ili JARVIS aweze kuona ishara za mikono na vitu."
                                } else {
                                    "Allow Camera access so JARVIS can see hand gestures, objects, and text."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                                modifier = Modifier.testTag("camera_vision_grant_permission_button")
                            ) {
                                Text(if (isSwahili) "Ruhusu Kamera" else "Grant Camera Access")
                            }
                        }
                    }
                }

                // Mode pills
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VisionMode.entries.forEach { mode ->
                        GlassPill(
                            label = if (isSwahili) mode.swahiliLabel else mode.label,
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Custom question
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = {
                        Text(
                            if (isSwahili) "Swali la hiari (k.m. 'Hii ni nini?')"
                            else "Optional question (e.g. 'What gesture is this?')"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("camera_vision_question_input")
                )

                // Action buttons row 1
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val frame = controller.captureFrame(maxDim = 768)
                            if (frame != null) {
                                onAnalyzeFrame(frame, selectedMode, question, false)
                            } else {
                                cameraError = if (isSwahili) "Picha haikupatikana. Jaribu tena." else "Could not grab camera frame yet."
                            }
                        },
                        enabled = hasCameraPermission && !isAnalyzing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JarvisColors.ArcCyan,
                            contentColor = JarvisColors.Slate950
                        ),
                        modifier = Modifier.weight(1f).testTag("camera_vision_scan_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isSwahili) "Angalia Sasa" else "Scan Now")
                    }
                    OutlinedButton(
                        onClick = { autoWatch = !autoWatch },
                        enabled = hasCameraPermission,
                        border = BorderStroke(
                            1.dp,
                            if (autoWatch) JarvisColors.Emerald else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.weight(1f).testTag("camera_vision_autowatch_button")
                    ) {
                        Text(
                            text = if (autoWatch) {
                                if (isSwahili) "Auto: IMEWASHWA" else "Auto-Watch: ON"
                            } else {
                                if (isSwahili) "Auto-Watch" else "Auto-Watch"
                            },
                            color = if (autoWatch) JarvisColors.Emerald else Color.White
                        )
                    }
                }

                // Action buttons row 2: Screen Vision & Pop Up
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSeeScreenPopup()
                        },
                        modifier = Modifier.weight(1f).testTag("camera_vision_see_screen_button")
                    ) {
                        Icon(Icons.Rounded.ScreenshotMonitor, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isSwahili) "Ona Skrini" else "See Screen")
                    }
                    OutlinedButton(
                        onClick = {
                            val txt = resultText.orEmpty()
                            if (txt.isNotBlank()) {
                                val title = if (isSwahili) "KAMERA YA JARVIS" else "CAMERA VISION"
                                onPopUpText(title, txt)
                            } else {
                                val frame = controller.captureFrame(maxDim = 768)
                                if (frame != null) {
                                    onAnalyzeFrame(frame, selectedMode, question, true)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("camera_vision_popup_button")
                    ) {
                        Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isSwahili) "Pop Up" else "Pop Up")
                    }
                }

                // Live result card
                if (!resultText.isNullOrBlank()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = JarvisColors.Emerald.copy(alpha = 0.55f),
                        padding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isSwahili) "Matokeo ya Maono" else "Vision Insight",
                                style = MaterialTheme.typography.labelLarge,
                                color = JarvisColors.Emerald
                            )
                            IconButton(onClick = { onSpeakResult(resultText) }) {
                                Icon(
                                    Icons.Rounded.VolumeUp,
                                    contentDescription = "Speak vision result",
                                    tint = JarvisColors.ArcCyan
                                )
                            }
                        }
                        Text(
                            text = resultText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
