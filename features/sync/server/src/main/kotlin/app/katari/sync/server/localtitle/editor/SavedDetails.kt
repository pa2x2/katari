package app.katari.sync.server.localtitle.editor

import app.katari.core.common.chapter.ChapterNumberText
import app.katari.core.common.entry.EntryStatus
import app.katari.localtitle.chapter.chapterName
import app.katari.localtitle.details.LocalTitleDetails
import kotlinx.serialization.json.JsonPrimitive

/**
 * What the `details.json` of the title [arranged] has to say for it to be what was set on the web page as [set]: only
 * what its files don't say themselves ([found]), so what they say later still counts, and what stood there [before].
 */
internal fun detailsToSave(
    set: LocalTitleDetails,
    before: LocalTitleDetails?,
    found: LocalTitleDetails,
    arranged: ArrangedTitle,
): LocalTitleDetails {
    fun <T> toSay(field: (LocalTitleDetails) -> T?, nothing: T? = null): T? {
        val value = field(set) ?: return null
        val isSaid = value != field(found) && !(value == nothing && field(found) == null)
        return value.takeIf { isSaid || (before != null && value == field(before)) }
    }
    return LocalTitleDetails(
        title = toSay({ it.title?.trim() }, nothing = ""),
        alternativeTitles = set.alternativeTitles?.map(String::trim)?.filter(String::isNotEmpty)?.ifEmpty { null },
        author = toSay({ it.author?.trim() }, nothing = ""),
        artist = toSay({ it.artist?.trim() }, nothing = ""),
        description = toSay({ it.description?.trim() }, nothing = ""),
        genre = toSay({ it.genre }, nothing = emptyList()),
        status = toSay({ it.status }, nothing = EntryStatus.UNKNOWN),
        language = toSay({ it.language }, nothing = ""),
        readingMode = toSay({ it.readingMode }),
        cover = set.cover?.ifBlank { null },
        background = set.background?.ifBlank { null },
        singleChapter = true.takeIf { set.singleChapter == true },
        chapters = set.chapters?.map { it.toSave(arranged) },
        leftOut = set.leftOut?.takeUnless { it.isEmpty() && set.chapters == null },
    )
}

private fun LocalTitleDetails.Chapter.toSave(title: ArrangedTitle) = LocalTitleDetails.Chapter(
    file = file,
    name = name?.trim()?.ifEmpty { null }
        .takeIf { it != chapterName(file.substringAfterLast('/'), isFolder = title.isFolder(file)) },
    number = number?.let { ChapterNumberText.normalize(it.content) }?.let(::numberToSave),
    group = group?.trim()?.ifEmpty { null },
    date = date,
    summary = summary?.trim()?.ifEmpty { null },
    preview = preview?.ifBlank { null },
    filler = true.takeIf { filler == true },
    subtitles = subtitles.takeUnless { it == title.namedSubtitles(file) },
    audio = audio.takeUnless { it == title.namedAudio(file) },
)

/** A number as one, as a person writes it, and 12a as text. */
private fun numberToSave(number: String): JsonPrimitive =
    number.toBigDecimalOrNull()?.let(::JsonPrimitive) ?: JsonPrimitive(number)
