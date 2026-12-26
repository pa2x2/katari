package tachiyomi.source.local.metadata

import app.katari.core.common.chapter.ChapterNumberText
import app.katari.core.common.entry.EntryStatus
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.details.LocalTitleDetails
import tachiyomi.core.metadata.comicinfo.ComicInfo
import tachiyomi.core.metadata.comicinfo.ComicInfoPublishingStatus
import tachiyomi.core.metadata.comicinfo.toEntryReadingMode
import tachiyomi.core.metadata.comicinfo.uploadDateMillis
import tachiyomi.domain.entry.model.chapterVolumeKey

/** What the `ComicInfo.xml` says about the comic. */
internal fun ComicInfo.titleInside() = LocalTitleDetails(
    title = series?.value,
    author = writer?.value,
    artist = listOfNotNull(
        penciller?.value,
        inker?.value,
        colorist?.value,
        letterer?.value,
        coverArtist?.value,
    )
        .flatMap { it.split(", ") }
        .distinct()
        .joinToString(", ") { it.trim() }
        .ifEmpty { null },
    description = summary?.value,
    genre = listOfNotNull(
        genre?.value,
        tags?.value,
        categories?.value,
    )
        .flatMap { it.split(", ") }
        .distinct()
        .map { it.trim() }
        .filterNot { it.isBlank() }
        .ifEmpty { null },
    status = EntryStatus.from(ComicInfoPublishingStatus.toEntryStatus(publishingStatus?.value)),
    language = language?.value,
    readingMode = manga?.toEntryReadingMode(),
)

/** What the `ComicInfo.xml` says about the chapter it is in. */
internal fun ComicInfo.chapterInside() = ChapterInside(
    name = title?.value,
    number = ChapterNumberText.normalize(number?.value),
    group = volume?.let { chapterVolumeKey(it.value) },
    // ComicInfo separates the people in a credit with commas
    scanlators = translator?.value?.split(',')?.map(String::trim)?.filter(String::isNotEmpty),
    language = language?.value,
    date = uploadDateMillis(),
)
