package com.privateagent.private_agent.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.privateagent.private_agent.data.model.AppMode
import com.privateagent.private_agent.ui.theme.JarvisColors

@Composable
fun LiquidGlassModeSwitcher(
    selectedMode: AppMode,
    onModeSelected: (AppMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val containerBg = if (isDark) Color(0xCC030D1D) else Color(0xE8F1F5F9)
    val containerBorder = if (isDark) JarvisColors.ArcCyan.copy(alpha = 0.38f) else JarvisColors.Slate200

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(containerBg)
            .border(BorderStroke(1.dp, containerBorder), RoundedCornerShape(26.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AppMode.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            val accent = when (mode) {
                AppMode.AGENT -> JarvisColors.IndigoLight
                AppMode.CHAT -> JarvisColors.Emerald
                AppMode.JARVIS -> JarvisColors.ArcCyan
            }
            val bg by animateColorAsState(
                targetValue = if (isSelected) accent.copy(alpha = if (isDark) 0.28f else 0.18f) else Color.Transparent,
                label = "mode_bg"
            )
            val stroke by animateColorAsState(
                targetValue = if (isSelected) JarvisColors.CyberIce.copy(alpha = 0.9f) else Color.Transparent,
                label = "mode_stroke"
            )
            val icon = when (mode) {
                AppMode.AGENT -> Icons.Rounded.TouchApp
                AppMode.CHAT -> Icons.Rounded.ChatBubbleOutline
                AppMode.JARVIS -> Icons.Rounded.AutoAwesome
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(bg)
                    .border(BorderStroke(1.dp, stroke), RoundedCornerShape(22.dp))
                    .clickable { onModeSelected(mode) }
                    .testTag("mode_tab_${mode.id}"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = mode.label,
                        tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) {
                            if (isDark) accent else JarvisColors.Slate900
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}
