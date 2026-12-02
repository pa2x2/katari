package eu.kanade.domain.source.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.language.sourceLanguageKey
import eu.kanade.domain.source.service.SourcePreferences
import tachiyomi.core.common.preference.getAndSet

@Inject
class ToggleLanguage(
    val preferences: SourcePreferences,
) {

    /** Turns [language] on, or off with every spelling of it that was stored. */
    fun await(language: String) {
        val key = sourceLanguageKey(language)
        preferences.enabledLanguages.getAndSet { enabled ->
            val stored = enabled.filterTo(HashSet()) { sourceLanguageKey(it) == key }
            if (stored.isEmpty()) enabled + key else enabled - stored
        }
    }
}
