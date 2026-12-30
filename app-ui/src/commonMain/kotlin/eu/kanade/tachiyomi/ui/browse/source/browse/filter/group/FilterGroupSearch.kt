package eu.kanade.tachiyomi.ui.browse.source.browse.filter.group

import app.katari.textsearch.SearchedText
import app.katari.textsearch.searchWords
import eu.kanade.tachiyomi.source.entry.EntryFilter

private const val SEARCHABLE_OPTION_THRESHOLD = 10

internal fun List<EntryFilter<*>>.hasSearchableOptionList(): Boolean {
    return count(EntryFilter<*>::isSearchableOption) > SEARCHABLE_OPTION_THRESHOLD
}

internal fun List<EntryFilter<*>>.filterGroupOptions(query: String): List<EntryFilter<*>> {
    val words = query.searchWords()
    if (words.isEmpty()) return this

    val names = filter(EntryFilter<*>::isSearchableOption).associateWith { SearchedText(it.name) }
    fun matching(allowTypos: Boolean) = names.filterValues { name ->
        words.all { name.match(it, allowTypos) != null }
    }.keys
    val matches = matching(allowTypos = false).ifEmpty { matching(allowTypos = true) }
    return filter { it !in names || it in matches }
}

private fun EntryFilter<*>.isSearchableOption(): Boolean {
    return this is EntryFilter.CheckBox || this is EntryFilter.TriState
}
