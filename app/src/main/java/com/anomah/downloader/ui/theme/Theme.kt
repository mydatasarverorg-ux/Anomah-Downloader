package com.anomah.downloader.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Minimal, calm graphite palette (no neon/AI gradients)
val BgPrimary = Color(0xFF0F1012)
val SurfaceCard = Color(0xFF17191C)
val SurfaceInput = Color(0xFF1F2227)
val BorderSubtle = Color(0xFF2A2D33)
val NavBarBg = Color(0xFF131518)

val AccentPrimary = Color(0xFFECEEF1)
val AccentPrimaryText = Color(0xFF111214)
val AccentMutedBg = Color(0xFF262A31)

val StatusSuccess = Color(0xFF56A873)
val StatusSuccessBg = Color(0xFF16261C)
val StatusWarn = Color(0xFFD19A45)
val StatusError = Color(0xFFD46A6A)
val StatusErrorBg = Color(0xFF291818)
val StatusInfo = Color(0xFF6B9AC4)

val TextPrimary = Color(0xFFECEEF1)
val TextSecondary = Color(0xFF9EA4AE)
val TextMuted = Color(0xFF6D737D)

private val AnomahMinimalColorScheme = darkColorScheme(
    primary = AccentPrimary,
    onPrimary = AccentPrimaryText,
    primaryContainer = AccentMutedBg,
    onPrimaryContainer = TextPrimary,
    secondary = StatusInfo,
    onSecondary = Color(0xFF0B131A),
    background = BgPrimary,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceInput,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = StatusError,
    onError = Color(0xFF260D0D)
)

@Composable
fun AnomahTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AnomahMinimalColorScheme,
        content = content
    )
}
