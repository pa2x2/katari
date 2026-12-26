package eu.kanade.tachiyomi.source

import eu.kanade.domain.source.language.SourceLanguages
import eu.kanade.domain.source.language.sourceLanguageKey
import eu.kanade.domain.source.language.statedLanguage
import eu.kanade.domain.source.service.SourcePreferences
import tachiyomi.domain.source.model.SourceDisplayInfo

fun SourceDisplayInfo.visualName(): String = withStore(sourceVisualName(ownName, lang))

/**
 * A source's [name] with its [lang] where it is in one, as Katari names sources: "MangaDex (ES-419)". A source in
 * several languages goes by its name alone.
 */
fun sourceVisualName(name: String, lang: String): String =
    if (statedLanguage(lang) == null) name else "$name (${lang.uppercase()})"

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
    val ownName = when {
        // For edge cases where user disables a source they got manga of in their library.
        hasOneActiveLanguages && !isInEnabledLanguages -> sourceVisualName(ownName, lang)
        // Hide the language tag when only one language is used.
        hasOneActiveLanguages && isInEnabledLanguages -> ownName
        else -> sourceVisualName(ownName, lang)
    }
    return withStore(ownName)
}
