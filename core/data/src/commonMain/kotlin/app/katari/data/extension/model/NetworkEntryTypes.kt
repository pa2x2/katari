package app.katari.data.extension.model

import eu.kanade.tachiyomi.source.entry.EntryType

internal fun List<String>.toSupportedEntryTypes(): Set<EntryType>? {
    return mapNotNullTo(linkedSetOf()) { value ->
        EntryType.entries.firstOrNull { value.equals(it.name, ignoreCase = true) }
    }
        .takeIf { it.isNotEmpty() }
}

/** Tachiyomi's library, whose indexes don't list entry types, has only manga; Katari's own started at 2.0. */
internal fun String.legacyMangaEntryTypes(): Set<EntryType>? =
    setOf(EntryType.MANGA).takeIf { substringBefore('.') == "1" }
