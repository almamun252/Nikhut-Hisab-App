package com.almamun252.nikhuthisab.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// ডার্ক মোডে ফোনের ওয়ালপেপারের রং (dynamic color) নেওয়া হয় না, যাতে সব ফোনে একই রকম সুন্দর দেখায়
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8AB4FF),
    onPrimary = Color(0xFF0B1B36),
    primaryContainer = Color(0xFF24406F),
    onPrimaryContainer = Color(0xFFD9E6FF),
    secondary = Color(0xFFA9BCD8),
    onSecondary = Color(0xFF142238),
    secondaryContainer = Color(0xFF2B3B55),
    onSecondaryContainer = Color(0xFFDCE6F5),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF05302B),
    background = DarkAppColors.background,
    onBackground = DarkAppColors.textPrimary,
    surface = DarkAppColors.card,
    onSurface = DarkAppColors.textPrimary,
    surfaceVariant = DarkAppColors.surfaceMuted,
    onSurfaceVariant = DarkAppColors.textSecondary,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = DarkAppColors.background,
    surfaceContainerLow = DarkAppColors.card,
    surfaceContainer = Color(0xFF1A263B),
    surfaceContainerHigh = Color(0xFF1C283E),
    surfaceContainerHighest = DarkAppColors.surfaceMuted,
    outline = Color(0xFF6B7C95),
    outlineVariant = DarkAppColors.border,
    error = Color(0xFFE5484D),
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

@Composable
fun NikhutHisabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+ (light mode only)
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        darkTheme -> DarkColorScheme
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            dynamicLightColorScheme(LocalContext.current)
        else -> LightColorScheme
    }

    CompositionLocalProvider(LocalAppColors provides if (darkTheme) DarkAppColors else LightAppColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
