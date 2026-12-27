package app.katari.entry.interactions.manga.download

import app.katari.core.common.chapter.chapterVolume
import eu.kanade.domain.source.language.contentLanguage
import eu.kanade.tachiyomi.source.entry.EntryCatalogueSource
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import tachiyomi.core.metadata.comicinfo.ComicInfo
import tachiyomi.core.metadata.comicinfo.ComicInfoPublishingStatus
import tachiyomi.core.metadata.comicinfo.comicInfoDateOf
import tachiyomi.core.metadata.comicinfo.toComicInfoManga
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.chapterSourceNumber

internal fun createComicInfo(
    entry: Entry,
    chapter: EntryChapter,
    categories: List<String>?,
    source: UnifiedSource,
): ComicInfo {
    val date = comicInfoDateOf(chapter.dateUpload)
    return ComicInfo(
        title = ComicInfo.Title(chapter.name),
        series = ComicInfo.Series(entry.title),
        number = chapter.takeIf { it.isRecognizedNumber }
            ?.let { chapterSourceNumber(it.chapterNumber, it.numberText) }
            ?.let { ComicInfo.Number(it) },
        // The schema's volume is a whole number
        volume = chapterVolume(chapter.groupKey)?.takeIf { it.all(Char::isDigit) }?.let { ComicInfo.Volume(it) },
        web = ComicInfo.Web(chapter.url.trim()),
        language = contentLanguage(entry, chapter.language, (source as? EntryCatalogueSource)?.lang)
            ?.let { ComicInfo.LanguageIso(it) },
        manga = entry.suggestedReadingMode?.toComicInfoManga(),
        summary = entry.description?.let { ComicInfo.Summary(it) },
        writer = entry.author?.let { ComicInfo.Writer(it) },
        penciller = entry.artist?.let { ComicInfo.Penciller(it) },
        translator = chapter.scanlator?.let { ComicInfo.Translator(it) },
        genre = entry.genre?.let { ComicInfo.Genre(it.joinToString()) },
        publishingStatus = ComicInfo.PublishingStatusTachiyomi(
            ComicInfoPublishingStatus.toComicInfoValue(entry.status.value),
        ),
        categories = categories?.let { ComicInfo.CategoriesTachiyomi(it.joinToString()) },
        source = ComicInfo.SourceMihon(source.name),
        inker = null,
        colorist = null,
        letterer = null,
        coverArtist = null,
        tags = null,
        year = date?.year,
        month = date?.month,
        day = date?.day,
    )
}
