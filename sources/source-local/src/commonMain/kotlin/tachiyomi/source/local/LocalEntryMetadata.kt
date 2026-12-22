package tachiyomi.source.local

import app.katari.core.common.extensions.EMPTY
import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.EntryUpdateStrategy
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import kotlinx.serialization.json.JsonObject
import tachiyomi.domain.entry.model.chapterVolumeKey

internal data class LocalEntryMetadata(
    var url: String,
    var title: String,
    var thumbnailUrl: String? = null,
    var artist: String? = null,
    var author: String? = null,
    var status: Int = SEntry.UNKNOWN,
    var description: String? = null,
    var genre: List<String>? = null,
    var readingMode: EntryReadingMode? = null,
    var language: String? = null,
    var updateStrategy: EntryUpdateStrategy = EntryUpdateStrategy.ALWAYS_UPDATE,
    var initialized: Boolean = false,
    var memo: JsonObject = JsonObject.EMPTY,
) {
    fun toSEntry(): SEntry = SEntry.create().also {
        it.url = url
        it.title = title
        it.artist = artist
        it.author = author
        it.description = description
        it.genre = genre
        it.readingMode = readingMode
        it.language = language
        it.status = status
        it.thumbnailUrl = thumbnailUrl
        it.updateStrategy = updateStrategy
        it.initialized = initialized
        it.memo = memo
        it.type = EntryType.MANGA
    }
}

internal fun SEntry.toLocalEntryMetadata(): LocalEntryMetadata {
    require(type == EntryType.MANGA) { "Local source only supports manga entries" }
    return LocalEntryMetadata(
        url = url,
        title = title,
        thumbnailUrl = thumbnailUrl,
        artist = artist,
        author = author,
        status = status,
        description = description,
        genre = genre,
        readingMode = readingMode,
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
    var volume: String? = null,
    var scanlators: List<String> = emptyList(),
    var language: String? = null,
    var dateUpload: Long = 0,
    var memo: JsonObject = JsonObject.EMPTY,
) {
    fun toSEntryChapter(): SEntryChapter = SEntryChapter.create().also {
        it.url = url
        it.name = name
        it.dateUpload = dateUpload
        it.number = number
        it.group = chapterVolumeKey(volume)
        it.scanlators = scanlators
        it.language = language
        it.memo = memo
    }
}
