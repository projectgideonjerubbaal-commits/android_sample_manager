package com.samplemanager.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Studio dark palette (ports src/index.css tokens)
object Studio {
    val bgApp = Color(0xFF0D0F14)
    val bgSidebar = Color(0xFF13161F)
    val bgCard = Color(0xFF181C27)
    val bgSurface = Color(0xFF202534)
    val bgHover = Color(0x0AFFFFFF)
    val bgActive = Color(0x1FA855F7)

    val primary = Color(0xFFA855F7)
    val primaryLight = Color(0xFFC084FC)
    val cyan = Color(0xFF06B6D4)
    val amber = Color(0xFFF59E0B)
    val emerald = Color(0xFF10B981)
    val rose = Color(0xFFF43F5E)

    val textPrimary = Color(0xFFF1F5F9)
    val textSecondary = Color(0xFF94A3B8)
    val textMuted = Color(0xFF64748B)
    val textDim = Color(0xFF475569)

    val border = Color(0xFF222838)
    val borderSubtle = Color(0xFF191E2B)
}

val StudioColorScheme: ColorScheme = darkColorScheme(
    primary = Studio.primary,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF3B0E67),
    onPrimaryContainer = Studio.primaryLight,
    secondary = Studio.cyan,
    onSecondary = Color.Black,
    background = Studio.bgApp,
    onBackground = Studio.textPrimary,
    surface = Studio.bgCard,
    onSurface = Studio.textPrimary,
    surfaceVariant = Studio.bgSurface,
    onSurfaceVariant = Studio.textSecondary,
    error = Studio.rose,
    onError = Color.Black
)

@Composable
fun SampleManagerTheme(content: @Composable () -> Unit) {
    androidx.compose.material3.MaterialTheme(
        colorScheme = StudioColorScheme,
        typography = androidx.compose.material3.Typography(),
        content = content
    )
}
