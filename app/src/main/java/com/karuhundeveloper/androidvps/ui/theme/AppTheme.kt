package com.karuhundeveloper.androidvps.ui.theme

import android.content.Context
import com.karuhundeveloper.androidvps.R

/** App appearance only; does not change the terminal's independent palette preference. */
internal enum class AppTheme(val key: String, val label: Int, val description: Int) {
    SYSTEM("system", R.string.theme_system, R.string.theme_system_description),
    LIGHT("light", R.string.theme_light, R.string.theme_light_description),
    DARK("dark", R.string.theme_dark, R.string.theme_dark_description),
    AMOLED("amoled", R.string.theme_amoled, R.string.theme_amoled_description);

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK, AMOLED -> true
    }

    fun save(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, key).apply()
    }

    companion object {
        private const val PREFS = "androidvps_ui"
        private const val KEY = "app_theme"

        fun current(context: Context): AppTheme {
            val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            return entries.firstOrNull { it.key == stored } ?: SYSTEM
        }
    }
}
