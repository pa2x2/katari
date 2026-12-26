package app.katari.sync.server.web.page.localsource

import app.katari.sync.records.localtitle.HeldFiles
import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.web.page.byteSizeText
import app.katari.sync.server.web.page.plural
import eu.kanade.tachiyomi.source.entry.EntryType

/** "Anime · 3 episodes · 412 MB", and how many files a device hasn't sent yet. */
internal fun titleSummary(title: StoredLocalTitle): String {
    val waiting = title.files.size - title.stored.count
    return listOfNotNull(
        typeName(title.type),
        chapterCountText(title.type, title.chapterCount),
        byteSizeText(title.stored.bytes),
        "${plural(waiting.toLong(), "file")} still on the way".takeIf { waiting > 0 },
    ).joinToString(" · ")
}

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
