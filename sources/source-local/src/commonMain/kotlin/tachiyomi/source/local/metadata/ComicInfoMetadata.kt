package tachiyomi.source.local.metadata

import app.katari.core.common.chapter.ChapterNumberText
import tachiyomi.core.metadata.comicinfo.ComicInfo
import tachiyomi.core.metadata.comicinfo.ComicInfoPublishingStatus
import tachiyomi.core.metadata.comicinfo.toComicInfoManga
import tachiyomi.core.metadata.comicinfo.toEntryReadingMode
import tachiyomi.core.metadata.comicinfo.uploadDateMillis
import tachiyomi.domain.entry.model.chapterVolumeKey
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata

internal fun LocalEntryMetadata.getComicInfo() = ComicInfo(
    series = ComicInfo.Series(title),
    summary = description?.let { ComicInfo.Summary(it) },
    writer = author?.let { ComicInfo.Writer(it) },
    penciller = artist?.let { ComicInfo.Penciller(it) },
    genre = genre?.joinToString(", ")?.let { ComicInfo.Genre(it) },
    publishingStatus = ComicInfo.PublishingStatusTachiyomi(ComicInfoPublishingStatus.toComicInfoValue(status)),
    title = null,
    number = null,
    volume = null,
    web = null,
    language = language?.let { ComicInfo.LanguageIso(it) },
    manga = readingMode?.toComicInfoManga(),
    translator = null,
    inker = null,
    colorist = null,
    letterer = null,
    coverArtist = null,
    tags = null,
    year = null,
    month = null,
    day = null,
    categories = null,
    source = null,
)

internal fun LocalEntryMetadata.copyFromComicInfo(comicInfo: ComicInfo) {
    comicInfo.series?.let { title = it.value }
    comicInfo.writer?.let { author = it.value }
    comicInfo.summary?.let { description = it.value }

    listOfNotNull(
        comicInfo.genre?.value,
        comicInfo.tags?.value,
        comicInfo.categories?.value,
    )
        .flatMap { it.split(", ") }
        .distinct()
        .map { it.trim() }
        .filterNot { it.isBlank() }
        .takeIf { it.isNotEmpty() }
        ?.let { genre = it }

    listOfNotNull(
        comicInfo.penciller?.value,
        comicInfo.inker?.value,
        comicInfo.colorist?.value,
        comicInfo.letterer?.value,
        comicInfo.coverArtist?.value,
    )
        .flatMap { it.split(", ") }
        .distinct()
        .joinToString(", ") { it.trim() }
        .takeIf { it.isNotEmpty() }
        ?.let { artist = it }

    comicInfo.manga?.toEntryReadingMode()?.let { readingMode = it }
    comicInfo.language?.let { language = it.value }

    status = ComicInfoPublishingStatus.toEntryStatus(comicInfo.publishingStatus?.value)
}

internal fun LocalEntryChapterMetadata.copyFromComicInfo(comicInfo: ComicInfo) {
    comicInfo.title?.let { name = it.value }
    ChapterNumberText.normalize(comicInfo.number?.value)?.let { number = it }
    comicInfo.volume?.let { group = chapterVolumeKey(it.value) }
    // ComicInfo separates the people in a credit with commas
    comicInfo.translator?.let { translator ->
        scanlators = translator.value.split(',').map(String::trim).filter(String::isNotEmpty)
    }
    comicInfo.language?.let { language = it.value }
    comicInfo.uploadDateMillis()?.let { dateUpload = it }
}
