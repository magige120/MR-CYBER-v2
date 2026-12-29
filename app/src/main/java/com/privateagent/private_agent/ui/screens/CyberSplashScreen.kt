package com.privateagent.private_agent.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privateagent.private_agent.R
import com.privateagent.private_agent.ui.components.CyberBrandWordmark
import com.privateagent.private_agent.ui.theme.JarvisColors
import com.privateagent.private_agent.ui.theme.JetBrainsMono

/**
 * Full-bleed cyber sentinel splash/loading screen matching the user's reference aesthetic:
 * dramatic hooded sentinel portrait, metallic-and-blue emblem mark, sweeping neon ring,
 * spaced "Loading..." caption, and electric-blue bottom horizon flare beam.
 */
@Composable
fun CyberSplashScreen(
    statusText: String = "Loading..."
) {
    val infinite = rememberInfiniteTransition(label = "cyber_splash")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "spinner_angle"
    )
    val flarePulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "flare_pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF01040B))
    ) {
        Image(
            painter = painterResource(R.drawable.img_cyber_splash_bg_1798571935914),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize()
        )

        // Smooth fade into pure midnight at the bottom so logo & spinner stay razor-crisp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x2201040B),
                        0.45f to Color(0x3301040B),
                        0.70f to Color(0xDC01040B),
                        1.0f to Color(0xFF01040B)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Futuristic angular silver + electric-blue monogram emblem with orbital swoosh
            Canvas(modifier = Modifier.size(width = 132.dp, height = 74.dp)) {
                val w = size.width
                val h = size.height
                // Left silver angular wing (J/A chevron)
                val leftWing = Path().apply {
                    moveTo(w * 0.14f, h * 0.80f)
                    lineTo(w * 0.34f, h * 0.18f)
                    lineTo(w * 0.45f, h * 0.18f)
                    lineTo(w * 0.60f, h * 0.56f)
                    lineTo(w * 0.48f, h * 0.56f)
                    lineTo(w * 0.39f, h * 0.32f)
                    lineTo(w * 0.26f, h * 0.80f)
                    close()
                }
                drawPath(
                    path = leftWing,
                    brush = Brush.linearGradient(
                        listOf(Color.White, Color(0xFFB5C7DC), Color(0xFF7B93B0))
                    )
                )
                // Right electric-blue angular wing
                val rightWing = Path().apply {
                    moveTo(w * 0.44f, h * 0.82f)
                    lineTo(w * 0.68f, h * 0.18f)
                    lineTo(w * 0.78f, h * 0.18f)
                    lineTo(w * 0.89f, h * 0.80f)
                    lineTo(w * 0.76f, h * 0.80f)
                    lineTo(w * 0.70f, h * 0.40f)
                    lineTo(w * 0.57f, h * 0.82f)
                    close()
                }
                drawPath(
                    path = rightWing,
                    brush = Brush.linearGradient(
                        listOf(JarvisColors.CyberIce, JarvisColors.ArcCyan, JarvisColors.CyberBlue)
                    )
                )
                // Orbital electric-blue slash arc sweeping across emblem
                val orbit = Path().apply {
                    moveTo(w * 0.10f, h * 0.88f)
                    cubicTo(w * 0.36f, h * 0.96f, w * 0.76f, h * 0.38f, w * 0.88f, h * 0.12f)
                }
                drawPath(
                    path = orbit,
                    color = JarvisColors.CyberBlue.copy(alpha = 0.45f),
                    style = Stroke(width = 8f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = orbit,
                    brush = Brush.horizontalGradient(
                        listOf(JarvisColors.CyberBlue, JarvisColors.CyberIce, JarvisColors.ArcCyan)
                    ),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
            }

            Spacer(Modifier.height(10.dp))
            CyberBrandWordmark(
                primaryText = "JARVIS",
                versionText = "V1",
                fontSize = 30.sp,
                showArcs = false
            )
            Spacer(Modifier.height(32.dp))

            // Thin luminous electric-blue sweep ring spinner
            Canvas(modifier = Modifier.size(56.dp)) {
                val strokeW = 3.5.dp.toPx()
                drawCircle(
                    color = Color(0xFF142A45),
                    radius = (size.minDimension - strokeW) / 2f,
                    style = Stroke(width = strokeW)
                )
                rotate(spinAngle) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.5f to JarvisColors.CyberBlue,
                            0.85f to JarvisColors.ArcCyan,
                            1.0f to JarvisColors.CyberIce
                        ),
                        startAngle = 0f,
                        sweepAngle = 210f,
                        useCenter = false,
                        topLeft = Offset(strokeW / 2f, strokeW / 2f),
                        size = Size(size.width - strokeW, size.height - strokeW),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMono,
                    letterSpacing = 3.0.sp
                ),
                color = JarvisColors.Slate200
            )
            Spacer(Modifier.height(36.dp))
        }

        // Signature glowing horizontal electric-blue lens flare beam along the bottom edge
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            val y = size.height * 0.55f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        JarvisColors.CyberIce.copy(alpha = 0.7f * flarePulse),
                        JarvisColors.ArcCyan.copy(alpha = 0.35f * flarePulse),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, y),
                    radius = size.width * 0.28f
                ),
                radius = size.width * 0.28f,
                center = Offset(size.width / 2f, y)
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        JarvisColors.CyberBlue.copy(alpha = 0.55f * flarePulse),
                        JarvisColors.CyberIce.copy(alpha = 0.95f * flarePulse),
                        JarvisColors.CyberBlue.copy(alpha = 0.55f * flarePulse),
                        Color.Transparent
                    )
                ),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 3f
            )
        }
    }
}
