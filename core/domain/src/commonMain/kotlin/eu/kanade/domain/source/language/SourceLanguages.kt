package eu.kanade.domain.source.language

import app.katari.language.api.tag.LanguageTag

/**
 * The one spelling of the language a source's [lang] names. Stores write a language their own way ("zh-hant",
 * "zh-Hant", "zh-TW"), and the app lists, groups, filters and turns on each language once, whichever spelling its
 * sources use. Keys that name no language ("all", "other") stay as written.
 */
fun sourceLanguageKey(lang: String): String = when (val tag = LanguageTag.parse(lang)?.value) {
    null -> lang
    // Stores use the region for the script these two are written in.
    "zh-CN" -> "zh-Hans"
    "zh-TW" -> "zh-Hant"
    else -> tag
}

/** Source languages as stored, holding a language whichever of its spellings was stored or is asked about. */
class SourceLanguages(languages: Collection<String>) {
    val keys: Set<String> = languages.mapTo(LinkedHashSet(), ::sourceLanguageKey)

    operator fun contains(lang: String): Boolean = sourceLanguageKey(lang) in keys
}
