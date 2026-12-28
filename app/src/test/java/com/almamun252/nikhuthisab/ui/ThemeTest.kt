package com.almamun252.nikhuthisab.ui

import android.app.Application
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.test.core.app.ApplicationProvider
import com.almamun252.nikhuthisab.data.ThemeMode
import com.almamun252.nikhuthisab.data.ThemePreferences
import com.almamun252.nikhuthisab.ui.theme.DarkAppColors
import com.almamun252.nikhuthisab.ui.theme.DarkTint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ThemeTest {
    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    /** WCAG AA asks for 4.5:1 for normal text. */
    @Test fun darkTextIsReadableOnEveryDarkSurface() = with(DarkAppColors) {
        val texts = mapOf(
            "primary" to textPrimary, "strong" to textStrong, "secondary" to textSecondary,
            "muted" to textMuted, "faint" to textFaint, "danger" to danger
        )
        for ((name, text) in texts) for (surface in listOf(canvas, background, card)) {
            assertTrue("$name: ${contrast(text, surface)}", contrast(text, surface) >= 4.5f)
        }
        for (tint in with(DarkTint) { listOf(green, red, amber, blue, indigo, teal) }) {
            assertTrue(contrast(textPrimary, tint) >= 4.5f)
        }
    }

    @Test fun themeFollowsThePhoneUntilTheUserChooses() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val preferences = ThemePreferences.get(app)
        assertEquals(ThemeMode.SYSTEM, preferences.mode.value)

        preferences.setMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, preferences.mode.value)
        val saved = app.getSharedPreferences("theme_settings", Context.MODE_PRIVATE)
        assertEquals("DARK", saved.getString("theme_mode", null))
    }
}
