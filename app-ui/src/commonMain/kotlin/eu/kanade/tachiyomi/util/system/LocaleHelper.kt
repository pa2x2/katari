package eu.kanade.tachiyomi.util.system

import app.katari.core.platform.PlatformContext
import app.katari.language.api.name.LanguageName
import app.katari.language.api.name.languageName
import app.katari.language.api.name.languageNameOrder
import app.katari.language.api.name.matches
import app.katari.language.api.tag.LanguageTag
import eu.kanade.domain.source.interactor.SourceListState
import eu.kanade.domain.source.language.sourceLanguageKey
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import java.util.Locale

/**
 * Names of source languages, and the order sources are grouped by language in. A source language is a language tag, or
 * "all" for a source in several languages.
 */
object LocaleHelper {

    /**
     * Sorts by name in the app's language, as [languageNameOrder] does, except keeps "all" (displayed as "Multi") at the
     * top. Read it each time it is used: it sorts for the app language of that moment.
     */
    val comparator: Comparator<String>
        get() {
            val names = languageNameOrder()
            return compareBy<String> { it != "all" }
                .then(compareBy(nullsLast(names)) { getSourceLanguageName(it) })
                .thenBy { it }
        }

    /**
     * Returns display name of a string language code.
     */
    fun getSourceDisplayName(lang: String?, context: PlatformContext): String {
        return when (lang) {
            SourceListState.LAST_USED_KEY -> context.stringResource(MR.strings.last_used_source)
            SourceListState.PINNED_KEY -> context.stringResource(MR.strings.pinned_sources)
            "other" -> context.stringResource(MR.strings.other_source)
            "all" -> context.stringResource(MR.strings.multi_lang)
            null -> ""
            else -> getSourceLanguageName(lang)?.name ?: lang
        }
    }

    /** The language [lang] stands for; null for "all" and the other keys that are no language. */
    fun getSourceLanguageName(lang: String): LanguageName? = when (lang) {
        // These parse as language codes ("all" is Allar), but in a source list they never mean one.
        "all", "other", SourceListState.PINNED_KEY, SourceListState.LAST_USED_KEY -> null
        else -> LanguageTag.parse(sourceLanguageKey(lang))?.languageName()
    }

    /** Whether [query] finds [lang] by its names or tag, or, for a key that is no language, by its display name. */
    fun sourceLanguageMatches(lang: String, query: String, context: PlatformContext): Boolean =
        getSourceLanguageName(lang)?.matches(query)
            ?: getSourceDisplayName(lang, context).contains(query.trim(), ignoreCase = true)

    fun getShortDisplayName(lang: String?, uppercase: Boolean = false): String {
        return when (lang) {
            null -> ""
            "es-419" -> "es-la"
            "zh-CN" -> "zh-hans"
            "zh-TW" -> "zh-hant"
            else -> lang
        }
            .let { if (uppercase) it.uppercase(Locale.ENGLISH) else it }
    }
}
