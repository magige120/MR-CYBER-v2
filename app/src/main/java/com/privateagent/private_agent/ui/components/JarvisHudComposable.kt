package com.privateagent.private_agent.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.privateagent.private_agent.R
import com.privateagent.private_agent.data.model.DetectedEmotion
import com.privateagent.private_agent.data.model.JarvisScreenStyle
import com.privateagent.private_agent.data.model.JarvisVisualState
import com.privateagent.private_agent.ui.theme.JarvisColors
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun JarvisHudComposable(
    style: JarvisScreenStyle,
    visualState: JarvisVisualState,
    soundLevel: Float,
    caption: String,
    partialTranscript: String,
    emotion: DetectedEmotion,
    alwaysOn: Boolean,
    floatingActive: Boolean,
    airGestures: Boolean,
    macroRecording: Boolean,
    onTapCore: () -> Unit,
    onToggleAlwaysOn: () -> Unit,
    onToggleFloating: () -> Unit,
    onOpenMultiTask: () -> Unit,
    onSelfEvolve: () -> Unit,
    onToggleAirGestures: () -> Unit,
    onToggleStyle: () -> Unit,
    onToggleMacro: () -> Unit,
    modifier: Modifier = Modifier
) {
    val targetAura = when (visualState) {
        JarvisVisualState.THINKING -> JarvisColors.QuantumViolet
        JarvisVisualState.SPEAKING -> JarvisColors.SolarGold
        JarvisVisualState.LISTENING -> JarvisColors.Emerald
        JarvisVisualState.ERROR -> JarvisColors.Crimson
        JarvisVisualState.IDLE -> JarvisColors.ArcCyan
    }
    val auraColor by animateColorAsState(targetAura, tween(260), label = "jarvis_aura")

    val infinite = rememberInfiniteTransition(label = "jarvis_hud_anim")
    val outerAngleState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing)),
        label = "outer_angle"
    )
    val midAngleState = infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(15000, easing = LinearEasing)),
        label = "mid_angle"
    )
    val pulseState = infinite.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "core_pulse"
    )
    val barCount = 48
    val barAnglesRad = remember {
        DoubleArray(barCount) { i -> Math.toRadians(i * (360.0 / barCount)) }
    }

    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val coreDesc = stringResource(
        if (style == JarvisScreenStyle.ARC_REACTOR) R.string.cd_arc_reactor else R.string.cd_jarvis_hologram
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(JarvisColors.PureBlack)
    ) {
        // Atmospheric hooded cyber sentinel + globe softly blended behind HUD rings
        Image(
            painter = painterResource(R.drawable.img_cyber_auth_bg_1798571934909),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize().alpha(0.32f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xCC01050D),
                        0.45f to Color(0x6601050D),
                        0.78f to Color(0xBA01040B),
                        1.0f to Color(0xF001040B)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        // Top HUD telemetry bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusChip(
                label = when (visualState) {
                    JarvisVisualState.IDLE -> "STANDBY"
                    JarvisVisualState.LISTENING -> "LISTENING"
                    JarvisVisualState.THINKING -> "PROCESSING"
                    JarvisVisualState.SPEAKING -> "VOCALIZING"
                    JarvisVisualState.ERROR -> "FAULT"
                },
                color = auraColor
            )
            Text(
                text = "TONE: ${emotion.label.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = JarvisColors.Slate400
            )
        }

        // Interactive Core Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                    .size(296.dp)
                    .semantics { contentDescription = coreDesc }
                    .testTag("jarvis_core_button")
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(-120f, 120f)
                            offsetY = (offsetY + dragAmount.y).coerceIn(-120f, 120f)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onTapCore() },
                            onDoubleTap = {
                                offsetX = 0f
                                offsetY = 0f
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                // Ambient radial aura + rotating armillary rings + vocal spectrum
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val outerAngle = outerAngleState.value
                    val midAngle = midAngleState.value
                    val pulse = pulseState.value
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.44f
                    val dynamicBoost = if (visualState == JarvisVisualState.LISTENING || visualState == JarvisVisualState.SPEAKING) {
                        1f + soundLevel * 0.18f
                    } else 1f

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(auraColor.copy(alpha = 0.28f), Color.Transparent),
                            center = center,
                            radius = baseR * 1.15f * pulse
                        ),
                        radius = baseR * 1.15f * pulse,
                        center = center
                    )

                    // Outer dashed segmented ring
                    rotate(outerAngle, pivot = center) {
                        for (i in 0 until 12) {
                            drawArc(
                                color = auraColor.copy(alpha = if (i % 3 == 0) 0.72f else 0.28f),
                                startAngle = i * 30f,
                                sweepAngle = 18f,
                                useCenter = false,
                                topLeft = Offset(center.x - baseR, center.y - baseR),
                                size = Size(baseR * 2, baseR * 2),
                                style = Stroke(width = if (i % 3 == 0) 4f else 2f)
                            )
                        }
                    }

                    // Counter-rotating inner armillary ring
                    val innerR = baseR * 0.80f
                    rotate(midAngle, pivot = center) {
                        drawArc(
                            color = auraColor.copy(alpha = 0.52f),
                            startAngle = 0f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = Offset(center.x - innerR, center.y - innerR),
                            size = Size(innerR * 2, innerR * 2),
                            style = Stroke(width = 3f)
                        )
                        drawArc(
                            color = auraColor.copy(alpha = 0.52f),
                            startAngle = 180f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = Offset(center.x - innerR, center.y - innerR),
                            size = Size(innerR * 2, innerR * 2),
                            style = Stroke(width = 3f)
                        )
                    }

                    // Radial vocal spectrum bars (rotated once in draw scope)
                    val spectrumBase = baseR * 0.88f
                    val isIdle = visualState == JarvisVisualState.IDLE
                    val barColor = auraColor.copy(alpha = if (isIdle) 0.25f else 0.78f)
                    rotate(outerAngle * 0.4f, pivot = center) {
                        for (i in 0 until barCount) {
                            val angleRad = barAnglesRad[i]
                            val cosA = cos(angleRad).toFloat()
                            val sinA = sin(angleRad).toFloat()
                            val len = if (isIdle) {
                                5f
                            } else {
                                val wave = ((sin(i * 0.7 + outerAngle * 0.1) + 1.0) * 0.5).toFloat()
                                when (visualState) {
                                    JarvisVisualState.LISTENING -> 8f + 26f * soundLevel * wave + 6f
                                    JarvisVisualState.SPEAKING -> 10f + 24f * wave * pulse
                                    JarvisVisualState.THINKING -> 6f + 14f * wave
                                    else -> 5f
                                }
                            }
                            val outerR = spectrumBase + len * dynamicBoost
                            drawLine(
                                color = barColor,
                                start = Offset(center.x + cosA * spectrumBase, center.y + sinA * spectrumBase),
                                end = Offset(center.x + cosA * outerR, center.y + sinA * outerR),
                                strokeWidth = 3f
                            )
                        }
                    }
                }

                // Core artwork (Arc Reactor or Hologram bust)
                if (style == JarvisScreenStyle.ARC_REACTOR) {
                    val resId = if (visualState == JarvisVisualState.SPEAKING) {
                        R.drawable.jarvis_core_gold
                    } else {
                        R.drawable.jarvis_core_cyan
                    }
                    Image(
                        painter = painterResource(resId),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(182.dp)
                            .clip(CircleShape)
                            .border(BorderStroke(1.5.dp, auraColor.copy(alpha = 0.7f)), CircleShape)
                    )
                } else {
                    val resId = when (visualState) {
                        JarvisVisualState.SPEAKING -> R.drawable.jarvis_male_hologram_gold
                        JarvisVisualState.THINKING -> R.drawable.jarvis_male_hologram_purple
                        else -> R.drawable.jarvis_male_hologram
                    }
                    Box(
                        modifier = Modifier
                            .size(216.dp)
                            .clip(RoundedCornerShape(108.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(resId),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().alpha(0.95f)
                        )
                        // Scanlines overlay
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            var y = 0f
                            while (y < size.height) {
                                drawLine(
                                    color = auraColor.copy(alpha = 0.08f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1f
                                )
                                y += 6f
                            }
                        }
                    }
                }
            }
        }

        // Subtitle / live caption bar in glowing chamfered cyber frame
        CyberFrameCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            accentColor = auraColor,
            cut = 14.dp,
            padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = if (visualState == JarvisVisualState.LISTENING && partialTranscript.isNotBlank()) {
                    partialTranscript
                } else caption,
                style = MaterialTheme.typography.bodyMedium,
                color = JarvisColors.Slate50,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Tap core to speak • Drag to move • Double-tap to recenter",
                style = MaterialTheme.typography.labelSmall,
                color = JarvisColors.Slate400,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Horizontal Action Pods
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HudActionPod("FLOATING", Icons.Rounded.PictureInPictureAlt, floatingActive, JarvisColors.ArcCyan, onToggleFloating)
            HudActionPod("ALWAYS-ON", Icons.Rounded.Hearing, alwaysOn, JarvisColors.Emerald, onToggleAlwaysOn)
            HudActionPod("MULTITASK", Icons.Rounded.CallSplit, false, JarvisColors.ArcCyan, onOpenMultiTask)
            HudActionPod("EVOLVE", Icons.Rounded.AutoFixHigh, false, JarvisColors.QuantumViolet, onSelfEvolve)
            HudActionPod("GESTURES", Icons.Rounded.PanTool, airGestures, JarvisColors.ArcCyan, onToggleAirGestures)
            HudActionPod(
                if (style == JarvisScreenStyle.ARC_REACTOR) "HOLOGRAM" else "ARC CORE",
                Icons.Rounded.SwapHoriz,
                false,
                JarvisColors.SolarGold,
                onToggleStyle
            )
            HudActionPod("MACRO", Icons.Rounded.FiberManualRecord, macroRecording, JarvisColors.CrimsonSoft, onToggleMacro)
        }
        }
    }
}

@Composable
private fun HudActionPod(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag("hud_pod_${label.lowercase().replace(' ', '_')}"),
        shape = RoundedCornerShape(14.dp),
        color = if (active) accent.copy(alpha = 0.28f) else JarvisColors.CyberPanel,
        border = BorderStroke(
            1.dp,
            if (active) JarvisColors.CyberIce else JarvisColors.ArcCyan.copy(alpha = 0.34f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else JarvisColors.Slate300,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (active) accent else JarvisColors.Slate200,
                maxLines = 1
            )
        }
    }
}
