package eu.kanade.tachiyomi.source

import eu.kanade.domain.source.language.SourceLanguages
import eu.kanade.domain.source.language.sourceLanguageKey
import eu.kanade.domain.source.language.statedLanguage
import eu.kanade.domain.source.service.SourcePreferences
import tachiyomi.domain.source.model.SourceDisplayInfo

fun SourceDisplayInfo.visualName(): String = sourceVisualName(name, lang)

/** A source's [name] with its [lang] where it has one, as Katari names sources: "MangaDex (ES-419)". */
fun sourceVisualName(name: String, lang: String): String = when {
    lang.isBlank() -> name
    // Sources name no language in several ways ("mul", "multi"), which mean the same to a reader
    statedLanguage(lang) == null -> "$name (${sourceLanguageKey(lang).uppercase()})"
    else -> "$name (${lang.uppercase()})"
}

fun SourceDisplayInfo.sourceNotInstalledName(): String =
    if (lang.isNotBlank()) visualName() else name

/** Names the source of a series; [seriesLanguage], where the source says it, stands in for the source's own. */
fun SourceDisplayInfo.getDisplayNameForEntryInfo(
    preferences: SourcePreferences,
    seriesLanguage: String? = null,
): String {
    val lang = seriesLanguage ?: lang
    val enabledLanguages = SourceLanguages(preferences.enabledLanguages.get()).keys
        .filter { statedLanguage(it) != null }
    val hasOneActiveLanguages = enabledLanguages.size == 1
    val isInEnabledLanguages = sourceLanguageKey(lang) in enabledLanguages
    return when {
        // For edge cases where user disables a source they got manga of in their library.
        hasOneActiveLanguages && !isInEnabledLanguages -> sourceVisualName(name, lang)
        // Hide the language tag when only one language is used.
        hasOneActiveLanguages && isInEnabledLanguages -> name
        else -> sourceVisualName(name, lang)
    }
}
