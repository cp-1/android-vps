package com.karuhundeveloper.androidvps.ui

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/** UI preference only; never change Debian's environment or the process-wide locale. */
enum class AppLanguage(val tag: String, val displayName: String) {
    ENGLISH("en", "English"),
    INDONESIAN("id", "Bahasa Indonesia");

    fun save(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit()

    companion object {
        private const val PREFS = "androidvps_ui"
        private const val KEY = "language"

        fun current(context: Context): AppLanguage {
            val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            return entries.firstOrNull { it.tag == stored } ?: systemLanguage(context)
        }

        private fun systemLanguage(context: Context): AppLanguage =
            when (context.resources.configuration.locales[0]?.language) {
                "id", "in" -> INDONESIAN
                else -> ENGLISH
            }

        fun wrap(context: Context): Context {
            val config = Configuration(context.resources.configuration)
            config.setLocales(LocaleList(Locale.forLanguageTag(current(context).tag)))
            return context.createConfigurationContext(config)
        }
    }
}
