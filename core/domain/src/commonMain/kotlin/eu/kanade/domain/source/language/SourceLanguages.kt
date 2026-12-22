package eu.kanade.domain.source.language

import app.katari.language.api.tag.LanguageTag

/** The key of a source in several languages. */
const val SEVERAL_LANGUAGES_KEY = "all"

/** The key of a source whose language isn't known, or whose content needs none. */
const val UNKNOWN_LANGUAGE_KEY = "other"

/**
 * The one spelling of the language a source's [lang] names. Stores write a language their own way ("zh-hant",
 * "zh-Hant", "zh-TW"), and the app lists, groups, filters and turns on each language once, whichever spelling its
 * sources use. Whatever names no language becomes [SEVERAL_LANGUAGES_KEY] or [UNKNOWN_LANGUAGE_KEY].
 */
fun sourceLanguageKey(lang: String): String =
    KEYS_OF_NO_LANGUAGE[lang.trim().lowercase()] ?: when (val tag = LanguageTag.parse(lang)?.value) {
        null -> lang
        // Stores use the region for the script these two are written in.
        "zh-CN" -> "zh-Hans"
        "zh-TW" -> "zh-Hant"
        else -> tag
    }

/**
 * The language [lang] says a source, series or chapter is in, as [sourceLanguageKey] spells it; null when it says none
 * or several.
 */
fun statedLanguage(lang: String?): String? =
    lang?.takeIf { LanguageTag.parse(it) != null }
        ?.let(::sourceLanguageKey)
        ?.takeUnless { it == SEVERAL_LANGUAGES_KEY || it == UNKNOWN_LANGUAGE_KEY }

/** Every way sources name no language; most of them would parse as the tag of one ("all" is Allar). */
private val KEYS_OF_NO_LANGUAGE = mapOf(
    SEVERAL_LANGUAGES_KEY to SEVERAL_LANGUAGES_KEY,
    "multi" to SEVERAL_LANGUAGES_KEY,
    "mul" to SEVERAL_LANGUAGES_KEY,
    UNKNOWN_LANGUAGE_KEY to UNKNOWN_LANGUAGE_KEY,
    "und" to UNKNOWN_LANGUAGE_KEY,
)

/** Source languages as stored, holding a language whichever of its spellings was stored or is asked about. */
class SourceLanguages(languages: Collection<String>) {
    val keys: Set<String> = languages.mapTo(LinkedHashSet(), ::sourceLanguageKey)

    operator fun contains(lang: String): Boolean = sourceLanguageKey(lang) in keys
}
