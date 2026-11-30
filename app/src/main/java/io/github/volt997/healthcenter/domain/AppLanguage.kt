package io.github.volt997.healthcenter.domain

import java.util.Locale

/** The languages the app ships with, plus the system-following default. */
enum class AppLanguage {
    SYSTEM,
    ENGLISH,
    POLISH,
    ;

    /**
     * The locale actually used for resources, dates, and numbers.
     *
     * With [SYSTEM], a supported device locale is kept whole so regional formats (for example
     * the difference between en-US and en-GB) still apply. The app currently ships English and
     * Polish; an unsupported system language falls back to English rather than mixing English
     * copy with another language's date formats.
     */
    fun effectiveLocale(systemLocale: Locale): Locale = when (this) {
        SYSTEM -> when (systemLocale.language.lowercase(Locale.ROOT)) {
            "pl" -> systemLocale
            "en" -> systemLocale
            else -> Locale.ENGLISH
        }

        ENGLISH -> Locale.ENGLISH
        POLISH -> Locale.forLanguageTag("pl-PL")
    }

    companion object {
        fun fromStored(value: String?): AppLanguage =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}
