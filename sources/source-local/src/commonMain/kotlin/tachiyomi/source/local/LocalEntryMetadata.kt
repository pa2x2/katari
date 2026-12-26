package tachiyomi.source.local

import app.katari.core.common.extensions.EMPTY
import eu.kanade.tachiyomi.source.entry.ChapterKind
import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.EntryUpdateStrategy
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import kotlinx.serialization.json.JsonObject

internal data class LocalEntryMetadata(
    val type: EntryType,
    var url: String,
    var title: String,
    var alternativeTitles: List<String> = emptyList(),
    var thumbnailUrl: String? = null,
    var backgroundUrl: String? = null,
    var artist: String? = null,
    var author: String? = null,
    var status: Int = SEntry.UNKNOWN,
    var description: String? = null,
    var genre: List<String>? = null,
    var readingMode: EntryReadingMode? = null,
    var singleChapter: Boolean = false,
    var language: String? = null,
    var updateStrategy: EntryUpdateStrategy = EntryUpdateStrategy.ALWAYS_UPDATE,
    var initialized: Boolean = false,
    var memo: JsonObject = JsonObject.EMPTY,
) {
    fun toSEntry(): SEntry = SEntry.create().also {
        it.url = url
        it.title = title
        it.alternativeTitles = alternativeTitles
        it.artist = artist
        it.author = author
        it.description = description
        it.genre = genre
        it.readingMode = readingMode
        it.singleChapter = singleChapter
        it.language = language
        it.status = status
        it.thumbnailUrl = thumbnailUrl
        it.backgroundUrl = backgroundUrl
        it.updateStrategy = updateStrategy
        it.initialized = initialized
        it.memo = memo
        it.type = type
    }
}

internal fun SEntry.toLocalEntryMetadata(): LocalEntryMetadata {
    return LocalEntryMetadata(
        type = type,
        url = url,
        title = title,
        alternativeTitles = alternativeTitles,
        thumbnailUrl = thumbnailUrl,
        backgroundUrl = backgroundUrl,
        artist = artist,
        author = author,
        status = status,
        description = description,
        genre = genre,
        readingMode = readingMode,
        singleChapter = singleChapter,
        language = language,
        updateStrategy = updateStrategy ?: EntryUpdateStrategy.ALWAYS_UPDATE,
        initialized = initialized,
        memo = memo,
    )
}

internal data class LocalEntryChapterMetadata(
    var url: String,
    var name: String,
    var number: String? = null,
    var group: String? = null,
    var scanlators: List<String> = emptyList(),
    var language: String? = null,
    var dateUpload: Long = 0,
    var summary: String? = null,
    var previewUrl: String? = null,
    var kind: ChapterKind = ChapterKind.REGULAR,
    var memo: JsonObject = JsonObject.EMPTY,
) {
    fun toSEntryChapter(): SEntryChapter = SEntryChapter.create().also {
        it.url = url
        it.name = name
        it.dateUpload = dateUpload
        it.summary = summary
        it.previewUrl = previewUrl
        it.kind = kind
        it.number = number
        it.group = group
        it.scanlators = scanlators
        it.language = language
        it.memo = memo
    }
}
