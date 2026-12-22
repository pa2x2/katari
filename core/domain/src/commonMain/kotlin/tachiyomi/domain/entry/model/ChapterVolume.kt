package tachiyomi.domain.entry.model

import app.katari.core.common.chapter.ChapterNumberText
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.SEntryChapterGroup

// A source that only says which volume a chapter is in, without a heading of its own, gets a chapter group for each
// volume. The group's key names the volume, so every place that keeps groups (the database, backups, sync) keeps the
// volume with it, and the app words the heading in its own language (ChapterGroupTitle).

private const val VOLUME_KEY_PREFIX = "katari.volume:"

/** Key of the group for the chapters of [volume], such as "3" or "3.5"; null when it names no volume. */
fun chapterVolumeKey(volume: String?): String? =
    ChapterNumberText.normalize(volume)?.takeIf { !it.startsWith('-') }?.let { VOLUME_KEY_PREFIX + it }

/** The volume of the chapters in the group [key]; null for a group a source declared itself. */
fun chapterVolume(key: String?): String? =
    key?.takeIf { it.startsWith(VOLUME_KEY_PREFIX) }?.removePrefix(VOLUME_KEY_PREFIX)

/** The groups of the volumes [groupKeys] name, in reading order, for a source that declares no groups itself. */
fun volumeChapterGroups(groupKeys: Collection<String?>): List<SEntryChapterGroup> = groupKeys
    .mapNotNull(::chapterVolume)
    .distinct()
    .sortedWith(compareBy(ChapterNumberText::toDecimal).thenBy { it })
    // Shown only by releases that don't know volume groups, which a record of the chapter may reach through sync
    .map { SEntryChapterGroup.create(key = VOLUME_KEY_PREFIX + it, title = "Volume $it") }

/** See [volumeChapterGroups]. */
fun List<SEntryChapter>.volumeGroups(): List<SEntryChapterGroup> = volumeChapterGroups(map(SEntryChapter::group))
