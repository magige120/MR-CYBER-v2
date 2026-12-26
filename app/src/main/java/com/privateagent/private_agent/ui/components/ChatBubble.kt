package com.privateagent.private_agent.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.privateagent.private_agent.data.model.ChatMessage
import com.privateagent.private_agent.data.model.ChatRole
import com.privateagent.private_agent.ui.theme.JarvisColors

@Composable
fun ChatBubble(
    message: ChatMessage,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val isUser = message.role == ChatRole.USER
    val isAction = message.role == ChatRole.ACTION
    val isSystem = message.role == ChatRole.SYSTEM

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        val (bg, border, textColor) = when {
            isUser -> Triple(
                if (isDark) Color(0xFF172554) else JarvisColors.Indigo,
                if (isDark) JarvisColors.IndigoLight.copy(alpha = 0.55f) else JarvisColors.Indigo,
                Color.White
            )
            isAction -> Triple(
                if (isDark) Color(0xCC0A1D29) else Color(0xFFE0F2FE),
                JarvisColors.ArcCyan.copy(alpha = 0.45f),
                if (isDark) JarvisColors.ArcCyan else JarvisColors.Slate900
            )
            isSystem -> Triple(
                if (isDark) Color(0xCC1E1B2E) else JarvisColors.Slate100,
                if (isDark) JarvisColors.QuantumViolet.copy(alpha = 0.45f) else JarvisColors.Slate300,
                if (isDark) JarvisColors.Slate200 else JarvisColors.Slate700
            )
            else -> Triple(
                if (isDark) Color(0xD90E1726) else Color.White,
                if (isDark) Color.White.copy(alpha = 0.14f) else JarvisColors.Slate200,
                MaterialTheme.colorScheme.onSurface
            )
        }

        val shape = RoundedCornerShape(
            topStart = 18.dp,
            topEnd = 18.dp,
            bottomStart = if (isUser) 18.dp else 4.dp,
            bottomEnd = if (isUser) 4.dp else 18.dp
        )

        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(shape)
                .background(bg)
                .border(BorderStroke(1.dp, border), shape)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column {
                if (!isUser) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when {
                                isAction -> Icons.Rounded.Bolt
                                isSystem -> Icons.Rounded.Info
                                else -> Icons.Rounded.AutoAwesome
                            },
                            contentDescription = null,
                            tint = when {
                                isAction -> JarvisColors.ArcCyan
                                isSystem -> JarvisColors.QuantumViolet
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = when {
                                isAction -> "ACTION"
                                isSystem -> "SYSTEM"
                                else -> "J.A.R.V.I.S."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.padding(top = 4.dp))
                }
                Text(
                    text = message.content + if (message.isStreaming) " ▌" else "",
                    style = if (isAction) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = textColor
                )
            }
        }
    }
}
