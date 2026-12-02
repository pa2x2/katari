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

    /** Turns off each of [languages], with every spelling of them that was stored. */
    fun turnOff(languages: Collection<String>) {
        val keys = languages.mapTo(HashSet(), ::sourceLanguageKey)
        preferences.enabledLanguages.getAndSet { enabled ->
            enabled.filterNotTo(HashSet()) { sourceLanguageKey(it) in keys }
        }
    }
}
