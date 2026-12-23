package com.fopgang.umpooling.profile

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.fopgang.umpooling.R
import java.util.Locale

/** The app's own language, independent of the phone's. [tag] is empty when following the phone. */
internal enum class AppLanguage(val tag: String, @StringRes val label: Int) {
    SYSTEM("", R.string.display_language_system),
    ENGLISH("en", R.string.display_language_english),
    MALAY("ms", R.string.display_language_malay);

    companion object {
        /** Maps a language tag list such as "ms-MY,en" to the first language the app ships. */
        fun fromTags(tags: String?): AppLanguage {
            val first = tags.orEmpty().substringBefore(',').substringBefore('-').lowercase(Locale.ROOT)
            return entries.firstOrNull { it.tag.isNotEmpty() && it.tag == first } ?: SYSTEM
        }
    }
}

/**
 * Applies [AppLanguage]. Android 13+ stores it per app (also shown in the phone's app settings);
 * older versions keep it in preferences and wrap each context through [wrap].
 */
internal object AppLocale {
    private const val PREFS = "display_preferences"
    private const val KEY = "language"

    fun current(context: Context): AppLanguage =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AppLanguage.fromTags(context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags())
        } else {
            AppLanguage.fromTags(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))
        }

    /** Switches language; the activity is recreated so every screen redraws in it. */
    fun apply(activity: Activity, language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (language == AppLanguage.SYSTEM) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language.tag)
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY, language.tag) }
            activity.recreate()
        }
    }

    /** Before Android 13, gives [base] the chosen language. Use from attachBaseContext. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val language = current(base)
        if (language == AppLanguage.SYSTEM) return base
        val locale = Locale.forLanguageTag(language.tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
        return base.createConfigurationContext(config)
    }
}
