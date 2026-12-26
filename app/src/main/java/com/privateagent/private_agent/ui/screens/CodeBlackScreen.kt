package com.privateagent.private_agent.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.privateagent.private_agent.ui.theme.JarvisColors

@Composable
fun CodeBlackScreen(
    tamperCount: Int,
    onVoiceDisarm: () -> Unit,
    onDisarm: () -> Unit
) {
    var topCornerTaps by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0003))
    ) {
        // CRT scanlines
        Canvas(modifier = Modifier.fillMaxSize()) {
            var y = 0f
            while (y < size.height) {
                drawLine(
                    color = JarvisColors.Crimson.copy(alpha = 0.08f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 2f
                )
                y += 8f
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = JarvisColors.Crimson)
                    Text(
                        text = "  KERNEL LOCKDOWN",
                        style = MaterialTheme.typography.labelMedium,
                        color = JarvisColors.Crimson
                    )
                }
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            topCornerTaps += 1
                            if (topCornerTaps >= 4) {
                                topCornerTaps = 0
                                onDisarm()
                            }
                        }
                        .testTag("code_black_secret_corner"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "0x${tamperCount.toString(16).uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisColors.Crimson.copy(alpha = 0.5f)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = JarvisColors.Crimson,
                    modifier = Modifier.size(84.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "CODE BLACK",
                    style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                    color = JarvisColors.Crimson
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "STARK SECURITY PROTOCOL ACTIVE",
                    style = MaterialTheme.typography.labelMedium,
                    color = JarvisColors.CrimsonSoft
                )
                Spacer(Modifier.height(20.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xAA1F0008))
                        .border(BorderStroke(1.dp, JarvisColors.Crimson.copy(alpha = 0.45f)), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("ERR_MEM_SHIELD: 0xDEADBEEF", style = MaterialTheme.typography.labelSmall, color = JarvisColors.CrimsonSoft)
                    Text("SENTRY_MOTION_EVENTS: $tamperCount", style = MaterialTheme.typography.labelSmall, color = JarvisColors.CrimsonSoft)
                    Text("ACCESS_STATE: RESTRICTED // AWAITING OVERRIDE", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                }
                Spacer(Modifier.height(20.dp))
                IconButton(
                    onClick = onVoiceDisarm,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(JarvisColors.Crimson.copy(alpha = 0.22f))
                        .border(BorderStroke(1.dp, JarvisColors.Crimson), RoundedCornerShape(32.dp))
                        .testTag("code_black_voice_button")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Speak override phrase", tint = Color.White)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Say \"override alpha\" or \"stand down jarvis\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x6622000A))
                    .border(BorderStroke(1.dp, JarvisColors.Crimson.copy(alpha = 0.6f)), RoundedCornerShape(16.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { onDisarm() },
                            onLongPress = { onDisarm() }
                        )
                    }
                    .testTag("code_black_override_bar"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "DOUBLE-TAP OR HOLD TO OVERRIDE",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
            }
        }
    }
}
