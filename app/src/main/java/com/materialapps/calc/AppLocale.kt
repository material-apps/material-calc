package com.materialapps.calc

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import com.materialapps.calc.data.SettingsKeys
import com.materialapps.calc.data.SharedPrefsStore
import java.util.Locale

/**
 * In-app language selection for the 20 UI locales.
 *
 * The tags mirror `res/xml/locales_config.xml`. [SYSTEM_TAG] follows the device language;
 * an explicit tag overrides it. The choice lives in the shared app preferences
 * ([SettingsKeys.APP_LOCALE], spec §10: `""` = system) so Settings exposes it alongside
 * the other app settings. Android 13+ persists and applies it through the platform
 * [LocaleManager]; older releases apply it by wrapping the activity base context. No
 * AppCompat dependency is needed.
 */
object AppLocale {

    /** Stored value that means "follow the system language" (spec §10: `""` = system). */
    const val SYSTEM_TAG = ""

    /** English is the source locale and the fallback for unsupported languages. */
    const val DEFAULT_TAG = "en"

    /**
     * Picker order: English first, then the other 19 supported locales alphabetical by English
     * language name (DESIGN.md Localization). The picker prepends [SYSTEM_TAG].
     */
    val SUPPORTED_TAGS = listOf(
        "en", "ar", "bn", "zh-CN", "zh-TW", "nl", "fr", "de", "hi",
        "id", "it", "ja", "ko", "pl", "pt", "ru", "es", "tr", "ur", "vi",
    )

    /** Stored mode for the picker: [SYSTEM_TAG] or one of [SUPPORTED_TAGS]. */
    fun selectedTag(context: Context): String =
        normalizeStored(SharedPrefsStore(context).getString(SettingsKeys.APP_LOCALE))

    /** Resolves the active tag, preferring the platform choice on Android 13+. */
    fun currentTag(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val tag = context.getSystemService(LocaleManager::class.java)
                ?.applicationLocales
                ?.takeIf { !it.isEmpty }
                ?.get(0)
                ?.toLanguageTag()
            if (!tag.isNullOrBlank()) return normalize(tag)
        }
        val stored = selectedTag(context)
        return if (stored == SYSTEM_TAG) normalize(systemTag()) else stored
    }

    /** Persists [tag] (or [SYSTEM_TAG]) and applies it immediately. */
    fun select(context: Context, tag: String) {
        val clean = normalizeStored(tag)
        SharedPrefsStore(context).putString(SettingsKeys.APP_LOCALE, clean)
        applyLocale(context, clean)
    }

    /**
     * Applies [tag] to the running process. Android 13+ switches the platform
     * [LocaleManager] locale, which updates the activity configuration; Android 12L and
     * older pick the stored tag up on the next [wrap] (call `recreate()` after [select]).
     * The process default locale is aligned on every API level so date/number formatters
     * match the UI.
     */
    fun applyLocale(context: Context, tag: String) {
        val clean = normalizeStored(tag)
        val effective = if (clean == SYSTEM_TAG) normalize(systemTag()) else clean
        Locale.setDefault(Locale.forLanguageTag(effective))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (clean == SYSTEM_TAG) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(clean)
                }
        }
    }

    /**
     * Wraps the base context on Android 12L and older, where the platform does not keep a
     * per-app locale. Android 13+ applies the [LocaleManager] choice itself. On every API
     * level the process default locale is aligned so date/number formatters match the UI.
     */
    fun wrap(context: Context): Context {
        val stored = selectedTag(context)
        if (stored == SYSTEM_TAG) {
            Locale.setDefault(Locale.forLanguageTag(normalize(systemTag())))
            return context
        }

        val locale = Locale.forLanguageTag(stored)
        Locale.setDefault(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return context

        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return context.createConfigurationContext(configuration)
    }

    /** Stored tags keep [SYSTEM_TAG]; anything else is mapped to a supported locale. */
    fun normalizeStored(tag: String?): String = when {
        tag.isNullOrBlank() || tag == "system" -> SYSTEM_TAG
        else -> normalize(tag)
    }

    /** First language in the device locale list, falling back to [DEFAULT_TAG]. */
    private fun systemTag(): String {
        val locales = Resources.getSystem().configuration.locales
        val locale = if (!locales.isEmpty) locales[0] else Locale.getDefault()
        return locale.toLanguageTag()
    }

    /**
     * Maps any platform tag (for example `pt-BR`, `zh-Hans-CN`, `en-GB`) onto one of the 20
     * supported tags, so the picker always has a valid selection. Unsupported languages
     * fall back to English.
     */
    fun normalize(tag: String?): String {
        val raw = tag?.substringBefore('-')?.lowercase(Locale.ROOT).orEmpty()
        // Android/Java canonicalize Indonesian to the legacy "in" code. Alias it back to the
        // BCP-47 "id" tag used by SUPPORTED_TAGS and localeConfig, otherwise the picker falls
        // through to English. "in" is the only legacy code that maps onto a supported language.
        val language = if (raw == "in") "id" else raw
        if (language == "zh") {
            val lower = tag.orEmpty().lowercase(Locale.ROOT)
            val traditional = lower.contains("hant") ||
                lower.contains("-tw") ||
                lower.contains("-hk") ||
                lower.contains("-mo")
            return if (traditional) "zh-TW" else "zh-CN"
        }
        return if (language in SUPPORTED_TAGS) language else DEFAULT_TAG
    }
}
