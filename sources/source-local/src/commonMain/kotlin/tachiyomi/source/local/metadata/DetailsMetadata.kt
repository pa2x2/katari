package tachiyomi.source.local.metadata

import app.katari.localtitle.details.LocalTitleDetails
import tachiyomi.source.local.LocalEntryMetadata

/** Takes what [details] say about the title, and leaves what they leave out as it was found. */
internal fun LocalEntryMetadata.copyFromDetails(details: LocalTitleDetails) {
    details.title?.let { title = it }
    details.author?.let { author = it }
    details.artist?.let { artist = it }
    details.description?.let { description = it }
    details.genre?.let { genre = it }
    details.status?.let { status = it.value }
    details.language?.let { language = it }
    details.readingMode?.let { readingMode = it }
}
