package tachiyomi.data.entry

import eu.kanade.tachiyomi.source.entry.EntryLength
import kotlin.time.Duration.Companion.milliseconds

private const val DURATION = "ms"
private const val PAGES = "p"

/** The length as `entries.length` stores it: a duration as `888000ms`, a page count as `9p`. */
fun EntryLength.toColumn(): String = when (this) {
    is EntryLength.Duration -> "${value.inWholeMilliseconds}$DURATION"
    is EntryLength.Pages -> "$count$PAGES"
}

/** Null for a unit this version doesn't know, such as one a newer device synced. */
fun String.toEntryLength(): EntryLength? = when {
    endsWith(DURATION) -> removeSuffix(DURATION).toLongOrNull()?.let { EntryLength.Duration(it.milliseconds) }
    endsWith(PAGES) -> removeSuffix(PAGES).toIntOrNull()?.let(EntryLength::Pages)
    else -> null
}
