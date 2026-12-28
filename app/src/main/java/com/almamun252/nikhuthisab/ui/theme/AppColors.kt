package com.almamun252.nikhuthisab.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * অ্যাপের নিজস্ব রং। স্ক্রিনে সরাসরি Color.White বা Color(0xFF1E293B) না লিখে এখান থেকে নিলে
 * লাইট ও ডার্ক দুই মোডেই ঠিক দেখাবে। যেমন: AppTheme.colors.card
 */
@Immutable
data class AppColors(
    val isDark: Boolean,
    val canvas: Color,          // মূল স্ক্রিনের (বটম বার সহ) ব্যাকগ্রাউন্ড
    val background: Color,      // অন্যান্য স্ক্রিনের ব্যাকগ্রাউন্ড
    val card: Color,            // কার্ড, ডায়ালগ, শিট, টপ বার
    val surfaceMuted: Color,    // ছোট বাটন, প্রোগ্রেস বারের ট্র্যাক, ডিভাইডার
    val toggleTrack: Color,     // রঙিন কার্ডের উপর ট্যাব টগলের ব্যাকগ্রাউন্ড
    val textPrimary: Color,
    val textStrong: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textFaint: Color,
    val placeholder: Color,     // খালি অবস্থার লেখা ও আইকন
    val outline: Color,         // ইনপুট বক্সের বর্ডার
    val border: Color,
    val dot: Color,
    val danger: Color           // ডিলিট, বাতিল ও সতর্কতার লেখা
)

internal val LightAppColors = AppColors(
    isDark = false,
    canvas = Color(0xFFF1F5F9),
    background = Color(0xFFF8FAFC),
    card = Color.White,
    surfaceMuted = Color(0xFFF1F5F9),
    toggleTrack = Color.White.copy(alpha = 0.5f),
    textPrimary = Color(0xFF1E293B),
    textStrong = Color(0xFF334155),
    textSecondary = Color(0xFF64748B),
    textMuted = Color.Gray,
    textFaint = Color(0xFF94A3B8),
    placeholder = Color.LightGray,
    outline = Color.LightGray,
    border = Color(0xFFE2E8F0),
    dot = Color(0xFFCBD5E1),
    danger = Color.Red
)

internal val DarkAppColors = AppColors(
    isDark = true,
    canvas = Color(0xFF0B1220),
    background = Color(0xFF0B1220),
    card = Color(0xFF162033),
    surfaceMuted = Color(0xFF223049),
    toggleTrack = Color.Black.copy(alpha = 0.28f),
    textPrimary = Color(0xFFE8EEF7),
    textStrong = Color(0xFFCBD5E1),
    textSecondary = Color(0xFFA3B3C9),
    textMuted = Color(0xFF94A3B8),
    textFaint = Color(0xFF8494AB),
    placeholder = Color(0xFF5B6B82),
    outline = Color(0xFF43536B),
    border = Color(0xFF2C3A50),
    dot = Color(0xFF475569),
    danger = Color(0xFFFF7B7B)
)

/** হালকা রঙিন ব্যাকগ্রাউন্ডের (যেমন সবুজ বা লাল আভা) ডার্ক মোডের রূপ। */
object DarkTint {
    val green = Color(0xFF12352F)
    val red = Color(0xFF3B1D2B)
    val amber = Color(0xFF3A2E17)
    val blue = Color(0xFF182F52)
    val indigo = Color(0xFF232A52)
    val teal = Color(0xFF103638)
}

internal val LocalAppColors = staticCompositionLocalOf { LightAppColors }

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
}

/** একবারই ব্যবহার হয় এমন রঙের জন্য: লাইটে [light], ডার্কে [dark]। */
@Composable
@ReadOnlyComposable
fun themed(light: Color, dark: Color): Color = if (AppTheme.colors.isDark) dark else light
