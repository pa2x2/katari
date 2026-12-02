package eu.kanade.tachiyomi.source.filter

import eu.kanade.tachiyomi.source.entry.EntryFilter

// The app's copy for the SDK filter values it edits, which have none for the reason EntryMediaCopies.kt gives. Each must
// pass every constructor property: one left out compiles and silently falls back to its default.

fun EntryFilter.Sort.Selection.copy(
    index: Int = this.index,
    ascending: Boolean = this.ascending,
): EntryFilter.Sort.Selection = EntryFilter.Sort.Selection(index = index, ascending = ascending)
