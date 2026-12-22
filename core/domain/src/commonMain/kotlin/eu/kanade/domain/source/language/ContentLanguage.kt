package eu.kanade.domain.source.language

import tachiyomi.domain.entry.model.Entry

/**
 * The language [entry]'s content is in as far as its source says: the [chapterLanguage] of the chapter at hand, or else
 * the series' own, or else the [sourceLanguage] everything there is in. Null when none of them names a language.
 */
fun contentLanguage(entry: Entry, chapterLanguage: String?, sourceLanguage: String?): String? =
    chapterLanguage ?: entry.language ?: statedLanguage(sourceLanguage)
