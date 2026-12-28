package com.almamun252.nikhuthisab.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * ইউজারের পছন্দ করা থিম। DataStore-এর বদলে SharedPreferences, কারণ প্রথম ফ্রেম আঁকার আগেই
 * মানটা লাগে, নাহলে অ্যাপ খোলার সময় এক ঝলক ভুল থিম দেখা যায়।
 */
class ThemePreferences private constructor(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("theme_settings", Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(
        ThemeMode.entries.find { it.name == prefs.getString(KEY_MODE, null) } ?: ThemeMode.SYSTEM
    )
    val mode: StateFlow<ThemeMode> = _mode

    fun setMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
        _mode.value = mode
    }

    companion object {
        private const val KEY_MODE = "theme_mode"

        @Volatile
        private var instance: ThemePreferences? = null

        fun get(context: Context): ThemePreferences = instance ?: synchronized(this) {
            instance ?: ThemePreferences(context).also { instance = it }
        }
    }
}
