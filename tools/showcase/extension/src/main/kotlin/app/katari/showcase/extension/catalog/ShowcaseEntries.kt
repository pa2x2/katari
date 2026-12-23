package app.katari.showcase.extension.catalog

import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import java.time.LocalDate
import java.time.ZoneOffset

/** A work as the app sees it, addressed as `/<work id>`; cover addresses are on [baseUrl]. */
internal fun ShowcaseWork.toEntry(baseUrl: String): SEntry = SEntry.create().also { entry ->
    entry.url = "/$id"
    entry.title = title
    entry.author = author
    entry.artist = artist
    entry.description = description
    entry.genre = genres
    entry.status = when (status) {
        "ongoing" -> SEntry.ONGOING
        "completed" -> SEntry.COMPLETED
        else -> SEntry.UNKNOWN
    }
    about?.let {
        entry.alternativeTitles = it.alternativeTitles
        entry.originalLanguage = it.originalLanguage
        entry.contentRating = it.contentRating.contentRating
        entry.facts = it.facts
        entry.links = it.links
    }
    entry.thumbnailUrl = "$baseUrl/$cover"
    entry.type = type.entryType
    entry.initialized = true
}

/** One of [work]'s chapters as the app sees it, addressed as `/<work id>/<chapter number>`. */
internal fun ShowcaseChapter.toChapter(work: ShowcaseWork, baseUrl: String): SEntryChapter =
    SEntryChapter.create().apply {
        url = "/${work.id}/${this@toChapter.number}"
        name = this@toChapter.name
        number = this@toChapter.number.toString()
        dateUpload = publishedAt()
        summary = this@toChapter.summary
        previewUrl = still?.let { "$baseUrl/$it" }
    }

internal fun ShowcaseChapter.publishedAt(): Long =
    LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
