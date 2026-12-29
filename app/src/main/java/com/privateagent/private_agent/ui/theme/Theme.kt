package com.privateagent.private_agent.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = JarvisColors.ArcCyan,
    onPrimary = JarvisColors.Slate950,
    primaryContainer = Color(0xFF042240),
    onPrimaryContainer = JarvisColors.CyberIce,
    secondary = JarvisColors.IndigoLight,
    onSecondary = JarvisColors.Slate950,
    secondaryContainer = JarvisColors.Slate800,
    onSecondaryContainer = JarvisColors.Slate100,
    tertiary = JarvisColors.QuantumViolet,
    onTertiary = Color.White,
    background = JarvisColors.Obsidian,
    onBackground = JarvisColors.Slate50,
    surface = JarvisColors.Slate900,
    onSurface = JarvisColors.Slate50,
    surfaceVariant = JarvisColors.Slate800,
    onSurfaceVariant = JarvisColors.Slate400,
    outline = JarvisColors.Slate700,
    outlineVariant = Color(0xFF0E2948),
    error = JarvisColors.Danger,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = JarvisColors.Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = JarvisColors.Slate900,
    secondary = JarvisColors.DeepCyan,
    onSecondary = Color.White,
    secondaryContainer = JarvisColors.Slate100,
    onSecondaryContainer = JarvisColors.Slate900,
    tertiary = JarvisColors.DeepViolet,
    onTertiary = Color.White,
    background = JarvisColors.Slate50,
    onBackground = JarvisColors.Slate900,
    surface = Color.White,
    onSurface = JarvisColors.Slate900,
    surfaceVariant = JarvisColors.Slate100,
    onSurfaceVariant = JarvisColors.Slate600,
    outline = JarvisColors.Slate300,
    outlineVariant = JarvisColors.Slate200,
    error = JarvisColors.Danger,
    onError = Color.White
)

val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class AppThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

@Composable
fun JarvisTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    forceDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = forceDark || when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
