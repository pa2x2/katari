package eu.kanade.tachiyomi.data.backup.conversion.mihon

import app.katari.core.common.chapter.chapterVolumeKey
import eu.kanade.domain.source.language.statedLanguage
import eu.kanade.tachiyomi.data.backup.conversion.CustomInfo
import eu.kanade.tachiyomi.data.backup.conversion.validMemo
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupChapterGroup
import eu.kanade.tachiyomi.data.backup.models.BackupEntry
import eu.kanade.tachiyomi.source.entry.ChapterCounts
import eu.kanade.tachiyomi.source.entry.EntryCounts
import eu.kanade.tachiyomi.source.entry.EntryRating
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.SEntry
import tachiyomi.domain.entry.adapter.asStored
import tachiyomi.domain.entry.adapter.otherThan
import tachiyomi.domain.entry.adapter.storedFacts
import tachiyomi.domain.entry.adapter.storedLinks
import tachiyomi.domain.entry.model.volumeChapterGroups

internal fun MihonManga.toBackupEntry(): BackupEntry = BackupEntry(
    source = source,
    url = url,
    title = title,
    displayName = customInfo.displayName,
    artist = artist,
    author = author,
    description = description,
    genre = genre,
    status = status.toEntryStatus(),
    thumbnailUrl = thumbnailUrl,
    dateAdded = dateAdded,
    chapters = chapters.map { it.toBackupChapter(entryLanguage = statedLanguage(language)) },
    chapterGroups = volumeChapterGroups(chapters.map { chapterVolumeKey(it.volume) })
        .map { BackupChapterGroup(key = it.key, title = it.title) },
    categories = categories,
    favorite = favorite,
    chapterFlags = chapterFlags.toLong(),
    viewerFlags = (viewerFlags ?: viewer).toLong(),
    history = history,
    updateStrategy = updateStrategy,
    favoriteModifiedAt = favoriteModifiedAt,
    excludedScanlators = excludedScanlators,
    notes = notes,
    initialized = initialized,
    memo = memo.validMemo(),
    nextUpdate = nextUpdate,
    backgroundUrl = banner?.takeIf(String::isNotBlank),
    contentRating = contentRating?.toLong(),
    suggestedReadingMode = readingMode?.toLong(),
    alternativeTitles = altTitles.otherThan(title),
    language = language,
    originalLanguage = originalLanguage,
    rating = score?.let { EntryRating(it, votes).asStored() },
    counts = EntryCounts(views, likes, followers).asStored(),
    facts = extraInfo.storedFacts(),
    links = externalLinks.storedLinks(),
    type = EntryType.MANGA,
)

// Mihon numbers Dropped 7 and Upcoming 8 since tachiyomix 1.7; Katari's Upcoming is 7, as in Aniyomi
private fun Int.toEntryStatus(): Int = when (this) {
    MIHON_DROPPED -> SEntry.DROPPED
    MIHON_UPCOMING -> SEntry.UPCOMING
    else -> this
}

private const val MIHON_DROPPED = 7
private const val MIHON_UPCOMING = 8

internal val MihonManga.customInfo: CustomInfo
    get() = CustomInfo.over(
        title = customTitle,
        artist = customArtist,
        author = customAuthor,
        description = customDescription,
        genre = customGenre,
        // TachiyomiJ2K and Yōkai write -1 for no custom status and read 0 as none too (CustomMangaManager, BackupManga)
        status = customStatus?.takeUnless { it == 0 || it == -1 }?.toEntryStatus(),
        cover = customThumbnailUrl,
        ownTitle = title,
        ownArtist = artist,
        ownAuthor = author,
        ownDescription = description,
        ownGenre = genre,
        ownStatus = status.toEntryStatus(),
        ownCover = thumbnailUrl,
    )

internal val MihonManga.hasSuwayomiMeta: Boolean
    get() = suwayomiMeta.isNotEmpty() || chapters.any { it.suwayomiMeta.isNotEmpty() }

/**
 * Whether the entry holds reading state worth carrying even outside the library. Restoring puts history on its chapter,
 * so history counts only where the backup holds that chapter.
 */
internal val MihonManga.hasProgress: Boolean
    get() = chapters.any { it.read || it.bookmark || it.lastPageRead > 0 } || history.any { it.url in chapterUrls }

/** Whether some of the entry's history is for chapters the backup doesn't hold, as in one made without chapters. */
internal val MihonManga.hasHistoryWithoutChapters: Boolean
    get() = history.any { it.url !in chapterUrls }

private val MihonManga.chapterUrls: Set<String>
    get() = chapters.mapTo(hashSetOf()) { it.url }

private fun MihonChapter.toBackupChapter(entryLanguage: String?): BackupChapter = BackupChapter(
    url = url,
    name = name,
    scanlator = scanlator,
    scanlators = scanlators,
    language = statedLanguage(language) ?: entryLanguage,
    read = read,
    bookmark = bookmark,
    lastPageRead = lastPageRead,
    dateFetch = dateFetch,
    dateUpload = dateUpload,
    chapterNumber = chapterNumber.toDouble(),
    numberText = number,
    groupKey = chapterVolumeKey(volume),
    sourceOrder = sourceOrder,
    memo = memo.validMemo(),
    previewUrl = thumbnailUrl?.takeIf(String::isNotBlank),
    // None sends 1:1 on purpose, so it is taken for the shape a source didn't say, as the extensions' own is
    previewAspectRatio = thumbnailAspectRatio.takeIf { thumbnailUrl != null && it != 1.0 }?.toFloat(),
    hasMusic = hasMusic,
    access = contentAccess.toLong(),
    unlockAt = unlockAt,
    note = note?.takeIf(String::isNotBlank),
    counts = ChapterCounts(views, likes).asStored(),
)
