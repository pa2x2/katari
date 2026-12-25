package tachiyomi.data.entry

import eu.kanade.tachiyomi.source.entry.EntryContentRating

// The `entries.content_rating` value is the rating's order, 0 Everyone to 3 Adults, which backups and sync records
// carry too: the order the SDK's ratings keep within a major version.

fun EntryContentRating.toColumn(): Long = ordinal.toLong()

fun Long.toEntryContentRating(): EntryContentRating? = EntryContentRating.entries.getOrNull(toInt())
