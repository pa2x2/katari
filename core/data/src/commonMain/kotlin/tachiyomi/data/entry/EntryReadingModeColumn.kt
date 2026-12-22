package tachiyomi.data.entry

import eu.kanade.tachiyomi.source.entry.EntryReadingMode

// The `entries.suggested_reading_mode` value is the mode's order, 0 right to left, 1 left to right, 2 long strip, which
// backups and sync records carry too, and which are Mihon's codes: the order the SDK's modes keep within a major
// version.

fun EntryReadingMode.toColumn(): Long = ordinal.toLong()

fun Long.toEntryReadingMode(): EntryReadingMode? = EntryReadingMode.entries.getOrNull(toInt())
