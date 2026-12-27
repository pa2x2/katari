package tachiyomi.domain.entry.model

import app.katari.core.common.chapter.ChapterNumberText
import app.katari.core.common.chapter.chapterVolume
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.SEntryChapterGroup

/** The groups of the volumes [groupKeys] name, in reading order, for a source that declares no groups itself. */
fun volumeChapterGroups(groupKeys: Collection<String?>): List<SEntryChapterGroup> = groupKeys
    .filterNotNull()
    .filter { chapterVolume(it) != null }
    .distinct()
    .sortedWith(compareBy<String> { ChapterNumberText.toDecimal(chapterVolume(it)) }.thenBy { it })
    // Shown only by releases that don't know volume groups, which a record of the chapter may reach through sync
    .map { SEntryChapterGroup.create(key = it, title = "Volume ${chapterVolume(it)}") }

/** See [volumeChapterGroups]. */
fun List<SEntryChapter>.volumeGroups(): List<SEntryChapterGroup> = volumeChapterGroups(map(SEntryChapter::group))
