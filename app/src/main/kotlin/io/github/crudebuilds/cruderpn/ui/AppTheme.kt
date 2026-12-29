package io.github.crudebuilds.cruderpn.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.github.crudebuilds.cruderpn.state.Theme

private val light = lightColorScheme(
    primary = Color(0xFF2F4BD8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE2FF),
    onPrimaryContainer = Color(0xFF0A1A66),
    secondaryContainer = Color(0xFFDDE2FF),
    onSecondaryContainer = Color(0xFF17256F),
    tertiary = Color(0xFF8A2F7B),
    background = Color(0xFFF7F8FC),
    surface = Color(0xFFF7F8FC),
    onSurface = Color(0xFF161A26),
    onSurfaceVariant = Color(0xFF545A6C),
    surfaceContainerLow = Color(0xFFF0F2F9),
    surfaceContainer = Color(0xFFE9ECF5),
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE1E5F1),
    outlineVariant = Color(0xFFD5D9E6),
)
private val dark = darkColorScheme(
    primary = Color(0xFFA9B6FF),
    onPrimary = Color(0xFF0C1C6B),
    primaryContainer = Color(0xFF2A3A94),
    onPrimaryContainer = Color(0xFFDFE3FF),
    secondaryContainer = Color(0xFF2B3357),
    onSecondaryContainer = Color(0xFFD5DCFF),
    tertiary = Color(0xFFF3A9E2),
    background = Color(0xFF101218),
    surface = Color(0xFF101218),
    onSurface = Color(0xFFE9EBF3),
    onSurfaceVariant = Color(0xFFA8AEC0),
    surfaceContainerLow = Color(0xFF161922),
    surfaceContainer = Color(0xFF1B1F2A),
    surfaceContainerHigh = Color(0xFF242936),
    surfaceContainerHighest = Color(0xFF2D3342),
    outlineVariant = Color(0xFF353B4B),
)

@Composable
fun Theme.isDark(): Boolean = when (this) {
    Theme.SYSTEM -> isSystemInDarkTheme()
    Theme.LIGHT -> false
    Theme.DARK -> true
}

/** The phone's own colours can be used from Android 12 on. */
@Composable
fun AppTheme(night: Boolean, phoneColours: Boolean, content: @Composable () -> Unit) {
    val colors = when {
        !phoneColours || Build.VERSION.SDK_INT < 31 -> if (night) dark else light
        night -> dynamicDarkColorScheme(LocalContext.current)
        else -> dynamicLightColorScheme(LocalContext.current)
    }
    MaterialTheme(colors, content = content)
}
