package tachiyomi.source.local.title

import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.SEntryChapterGroup

/** The [chapters] of a title, newest first, and the [groups] they are in, in reading order. */
internal class LocalChapterList(val chapters: List<SEntryChapter>, val groups: List<SEntryChapterGroup>)
