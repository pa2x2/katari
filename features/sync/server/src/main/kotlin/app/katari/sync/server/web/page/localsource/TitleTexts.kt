package app.katari.sync.server.web.page.localsource

import app.katari.sync.records.localtitle.HeldFiles
import app.katari.sync.server.web.page.byteSizeText
import app.katari.sync.server.web.page.plural
import eu.kanade.tachiyomi.source.entry.EntryType

/** The types as the pages list them. */
internal val ORDERED_TYPES = listOf(EntryType.MANGA, EntryType.BOOK, EntryType.ANIME)

internal fun typeName(type: EntryType): String = when (type) {
    EntryType.MANGA -> "Comics"
    EntryType.BOOK -> "Books"
    EntryType.ANIME -> "Anime"
}

internal fun chapterCountText(type: EntryType, count: Int): String =
    plural(
        count.toLong(),
        when (type) {
            EntryType.MANGA -> "chapter"
            // A book's file is a whole volume, which holds chapters of its own
            EntryType.BOOK -> "file"
            EntryType.ANIME -> "episode"
        },
    )

/** "3 files, 412 MB". */
internal fun filesText(
    files: HeldFiles,
): String = "${plural(files.count.toLong(), "file")}, ${byteSizeText(files.bytes)}"
