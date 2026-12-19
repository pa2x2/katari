package app.katari.entry.interactions.book.content

import app.katari.language.api.tag.LanguageTag
import eu.kanade.tachiyomi.source.entry.EntryCatalogueSource
import eu.kanade.tachiyomi.source.entry.UnifiedSource

internal fun Iterable<String>.normalizedBookContentLanguages(): List<String> {
    return mapNotNull { candidate ->
        candidate
            .takeUnless { it.trim().lowercase() in NON_LANGUAGE_SOURCE_TAGS }
            ?.let(LanguageTag::parse)
            ?.value
    }.distinct()
}

/** The languages the [source]'s books are written in: its own language, unless it serves several. */
internal fun bookSourceLanguages(source: UnifiedSource?): List<String> =
    listOfNotNull((source as? EntryCatalogueSource)?.lang).normalizedBookContentLanguages()

private val NON_LANGUAGE_SOURCE_TAGS = setOf("all", "other")
