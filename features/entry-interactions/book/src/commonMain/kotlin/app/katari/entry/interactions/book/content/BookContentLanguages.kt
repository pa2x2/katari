package app.katari.entry.interactions.book.content

import app.katari.language.api.tag.LanguageTag
import eu.kanade.domain.source.language.contentLanguage
import eu.kanade.domain.source.language.statedLanguage
import eu.kanade.tachiyomi.source.entry.EntryCatalogueSource
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

internal fun Iterable<String>.normalizedBookContentLanguages(): List<String> {
    return mapNotNull { candidate ->
        candidate
            .takeIf { statedLanguage(it) != null }
            ?.let(LanguageTag::parse)
            ?.value
    }.distinct()
}

/** The languages [entry]'s [chapter] is written in: the one the [source] says, if it says any. */
internal fun bookSourceLanguages(source: UnifiedSource?, entry: Entry, chapter: EntryChapter): List<String> =
    listOfNotNull(contentLanguage(entry, chapter.language, (source as? EntryCatalogueSource)?.lang))
        .normalizedBookContentLanguages()
