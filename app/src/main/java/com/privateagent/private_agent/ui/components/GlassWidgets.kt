package com.privateagent.private_agent.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privateagent.private_agent.ui.theme.JarvisColors
import com.privateagent.private_agent.ui.theme.Orbitron

/**
 * Chamfered octagonal cyber shape reminiscent of the glowing reference HUD panel.
 */
fun cyberChamferShape(cut: Dp = 18.dp): GenericShape = GenericShape { size, _ ->
    val c = (cut.value * 2.6f).coerceAtMost(minOf(size.width, size.height) * 0.25f)
    moveTo(c, 0f)
    lineTo(size.width - c, 0f)
    lineTo(size.width, c)
    lineTo(size.width, size.height - c)
    lineTo(size.width - c, size.height)
    lineTo(c, size.height)
    lineTo(0f, size.height - c)
    lineTo(0f, c)
    close()
}

@Composable
fun LiquidGlassScaffold(
    modifier: Modifier = Modifier,
    ambientColor: Color = JarvisColors.ArcCyan,
    secondaryGlow: Color = JarvisColors.CyberBlue,
    pureBlack: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = pureBlack || MaterialTheme.colorScheme.background.luminance() < 0.35f
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                when {
                    pureBlack -> JarvisColors.PureBlack
                    isDark -> JarvisColors.Obsidian
                    else -> JarvisColors.Slate50
                }
            )
    ) {
        if (isDark && !pureBlack) {
            // Deep cyber-lab background gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF01060F),
                                Color(0xFF031024),
                                Color(0xFF01040A)
                            )
                        )
                    )
            )
            // Soft upper electric-blue atmospheric halo
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(ambientColor.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(540f, 380f),
                            radius = 820f
                        )
                    )
            )
            // Bottom electric-blue horizon flare beam matching reference screens
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    secondaryGlow.copy(alpha = 0.38f),
                                    ambientColor.copy(alpha = 0.72f),
                                    secondaryGlow.copy(alpha = 0.38f),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(0f, size.height - 6f),
                            end = Offset(size.width, size.height - 6f),
                            strokeWidth = 6f
                        )
                    }
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    cornerRadius: Dp = 18.dp,
    padding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val fill = if (isDark) JarvisColors.CyberPanel else Color(0xE8FFFFFF)
    val stroke = borderColor ?: if (isDark) JarvisColors.ArcCyan.copy(alpha = 0.48f) else JarvisColors.Slate200
    val shape = RoundedCornerShape(cornerRadius)

    val baseModifier = modifier
        .clip(shape)
        .background(
            brush = if (isDark) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xE8041225),
                        fill,
                        Color(0xEC020915)
                    )
                )
            } else {
                Brush.verticalGradient(listOf(fill, fill))
            }
        )
        .border(BorderStroke(1.2.dp, stroke), shape)
        .let { if (isDark) it.drawBehind {
            // Subtle top neon highlight edge
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, stroke.copy(alpha = 0.9f), Color.Transparent)
                ),
                start = Offset(size.width * 0.12f, 2f),
                end = Offset(size.width * 0.88f, 2f),
                strokeWidth = 2.5f
            )
        } else it }
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Column(
        modifier = baseModifier.padding(padding),
        content = content
    )
}

/**
 * Hero chamfered octagonal cyber frame with layered electric-blue neon edge glow
 * and bright side accents matching the reference login panel.
 */
@Composable
fun CyberFrameCard(
    modifier: Modifier = Modifier,
    accentColor: Color = JarvisColors.ArcCyan,
    cut: Dp = 20.dp,
    padding: PaddingValues = PaddingValues(horizontal = 22.dp, vertical = 26.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val cutPx = with(LocalDensity.current) { cut.toPx() }
    val panelShape = GenericShape { size, _ ->
        val c = cutPx.coerceAtMost(minOf(size.width, size.height) * 0.25f)
        moveTo(c, 0f)
        lineTo(size.width - c, 0f)
        lineTo(size.width, c)
        lineTo(size.width, size.height - c)
        lineTo(size.width - c, size.height)
        lineTo(c, size.height)
        lineTo(0f, size.height - c)
        lineTo(0f, c)
        close()
    }

    Box(
        modifier = modifier
            .drawBehind {
                val c = cutPx.coerceAtMost(minOf(size.width, size.height) * 0.25f)
                val path = Path().apply {
                    moveTo(c, 0f)
                    lineTo(size.width - c, 0f)
                    lineTo(size.width, c)
                    lineTo(size.width, size.height - c)
                    lineTo(size.width - c, size.height)
                    lineTo(c, size.height)
                    lineTo(0f, size.height - c)
                    lineTo(0f, c)
                    close()
                }
                // Layered outer neon glow halo
                drawPath(path, color = JarvisColors.CyberBlue.copy(alpha = 0.20f), style = Stroke(width = 22f))
                drawPath(path, color = accentColor.copy(alpha = 0.36f), style = Stroke(width = 10f))
            }
            .clip(panelShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xEB04152C),
                        Color(0xEB020A17),
                        Color(0xF0010712)
                    )
                )
            )
            .drawBehind {
                val c = cutPx.coerceAtMost(minOf(size.width, size.height) * 0.25f)
                val path = Path().apply {
                    moveTo(c, 1.5f)
                    lineTo(size.width - c, 1.5f)
                    lineTo(size.width - 1.5f, c)
                    lineTo(size.width - 1.5f, size.height - c)
                    lineTo(size.width - c, size.height - 1.5f)
                    lineTo(c, size.height - 1.5f)
                    lineTo(1.5f, size.height - c)
                    lineTo(1.5f, c)
                    close()
                }
                // Bright primary bevel rim
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        listOf(
                            JarvisColors.CyberIce.copy(alpha = 0.95f),
                            accentColor,
                            JarvisColors.CyberBlue.copy(alpha = 0.85f),
                            accentColor
                        )
                    ),
                    style = Stroke(width = 3.5f)
                )
                // Inner delicate inset technical border
                val inset = 12f
                val ic = (c - inset * 0.4f).coerceAtLeast(8f)
                val innerPath = Path().apply {
                    moveTo(inset + ic, inset)
                    lineTo(size.width - inset - ic, inset)
                    lineTo(size.width - inset, inset + ic)
                    lineTo(size.width - inset, size.height - inset - ic)
                    lineTo(size.width - inset - ic, size.height - inset)
                    lineTo(inset + ic, size.height - inset)
                    lineTo(inset, size.height - inset - ic)
                    lineTo(inset, inset + ic)
                    close()
                }
                drawPath(innerPath, color = accentColor.copy(alpha = 0.22f), style = Stroke(width = 1.5f))

                // Bright energy rail accents on left and right sides
                val railY1 = size.height * 0.28f
                val railY2 = size.height * 0.44f
                drawLine(JarvisColors.CyberIce, Offset(2f, railY1), Offset(2f, railY2), strokeWidth = 5f, cap = StrokeCap.Round)
                drawLine(JarvisColors.CyberIce, Offset(size.width - 2f, railY1), Offset(size.width - 2f, railY2), strokeWidth = 5f, cap = StrokeCap.Round)
            }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(padding),
            content = content
        )
    }
}

/**
 * Signature luminous ice-white-to-sky-blue glowing primary pill button matching the reference Log In CTA.
 */
@Composable
fun CyberPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    val pill = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .shadow(
                elevation = if (enabled) 18.dp else 0.dp,
                shape = pill,
                ambientColor = JarvisColors.ArcCyan,
                spotColor = JarvisColors.ArcCyan
            )
            .clip(pill)
            .background(
                if (enabled) {
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFC9EEFF),
                            Color(0xFFFFFFFF),
                            Color(0xFFD8F4FF)
                        )
                    )
                } else {
                    Brush.horizontalGradient(listOf(Color(0xFF1D334D), Color(0xFF1D334D)))
                }
            )
            .border(
                BorderStroke(1.2.dp, if (enabled) JarvisColors.CyberIce else JarvisColors.Slate700),
                pill
            )
            .clickable(enabled = enabled && !isLoading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = JarvisColors.Slate950,
                strokeWidth = 2.4.dp
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = if (enabled) Color(0xFF041224) else JarvisColors.Slate400
            )
        }
    }
}

/**
 * Futuristic metallic-silver + electric-blue wordmark with curved glowing energy arcs.
 */
@Composable
fun CyberBrandWordmark(
    primaryText: String = "JARVIS",
    versionText: String = "V1",
    fontSize: TextUnit = 32.sp,
    showArcs: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (showArcs) {
            Canvas(modifier = Modifier.width(280.dp).height(68.dp)) {
                // Upper curved electric-blue energy swoosh
                val topArc = Path().apply {
                    moveTo(size.width * 0.14f, size.height * 0.28f)
                    quadraticTo(size.width * 0.45f, -size.height * 0.08f, size.width * 0.80f, size.height * 0.20f)
                }
                drawPath(
                    path = topArc,
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, JarvisColors.ArcCyan, JarvisColors.CyberIce, Color.Transparent)
                    ),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
                // Lower curved electric-blue energy swoosh
                val botArc = Path().apply {
                    moveTo(size.width * 0.18f, size.height * 0.82f)
                    quadraticTo(size.width * 0.50f, size.height * 1.12f, size.width * 0.84f, size.height * 0.78f)
                }
                drawPath(
                    path = botArc,
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, JarvisColors.CyberBlue, JarvisColors.ArcCyan, Color.Transparent)
                    ),
                    style = Stroke(width = 3f, cap = StrokeCap.Round)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "$primaryText ",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = Orbitron,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 1.8.sp,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFFFFFF), Color(0xFFD2DFEE), Color(0xFF8CA1BC))
                    )
                )
            )
            Text(
                text = versionText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = Orbitron,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 1.4.sp,
                    brush = Brush.verticalGradient(
                        listOf(JarvisColors.CyberIce, JarvisColors.ArcCyan, JarvisColors.CyberBlue)
                    )
                )
            )
        }
    }
}

@Composable
fun GlassPill(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = JarvisColors.ArcCyan,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val bg = when {
        selected -> accentColor.copy(alpha = if (isDark) 0.24f else 0.16f)
        isDark -> JarvisColors.CyberPanelAlt
        else -> Color(0xE6FFFFFF)
    }
    val stroke = when {
        selected -> JarvisColors.CyberIce.copy(alpha = 0.9f)
        isDark -> JarvisColors.ArcCyan.copy(alpha = 0.26f)
        else -> JarvisColors.Slate200
    }
    val textColor = when {
        selected -> if (isDark) JarvisColors.CyberIce else JarvisColors.Slate900
        isDark -> JarvisColors.Slate200
        else -> JarvisColors.Slate700
    }

    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = RoundedCornerShape(24.dp),
        color = bg,
        border = BorderStroke(1.dp, stroke)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accentColor else textColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun GlassSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = JarvisColors.ArcCyan
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = if (checked) 0.24f else 0.12f))
                    .border(1.dp, accentColor.copy(alpha = if (checked) 0.65f else 0.22f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor.copy(alpha = 0.88f)
            )
        )
    }
}

@Composable
fun GlassSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = JarvisColors.ArcCyan
) {
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = JarvisColors.CyberIce,
                activeTrackColor = accentColor
            )
        )
    }
}

@Composable
fun ServiceStatusDot(
    active: Boolean,
    modifier: Modifier = Modifier,
    activeColor: Color = JarvisColors.ArcCyan,
    inactiveColor: Color = JarvisColors.Warning
) {
    Box(
        modifier = modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(if (active) activeColor else inactiveColor)
            .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
    )
}

@Composable
fun StatusChip(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.68f))
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
