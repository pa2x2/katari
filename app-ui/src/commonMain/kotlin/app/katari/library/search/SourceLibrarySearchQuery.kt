package app.katari.library.search

import app.katari.domain.library.model.search.AndNode
import app.katari.domain.library.model.search.EntryField
import app.katari.domain.library.model.search.ExactSourceQueryNode
import app.katari.domain.library.model.search.FieldQueryNode
import app.katari.domain.library.model.search.OrNode
import app.katari.domain.library.model.search.QueryNode
import tachiyomi.domain.source.model.SourceDisplayInfo

/**
 * The library search for one source's entries. It uses the `source` field, because a query starting with `src:` is
 * read as an exact source id.
 */
fun SourceDisplayInfo.librarySearchQuery(): String {
    if (!hasKnownName) return "srcid:$id"
    val quotedName = when {
        '"' !in name -> "\"$name\""
        '\'' !in name -> "'$name'"
        else -> return "srcid:$id"
    }
    return if (lang.isBlank()) "source:$quotedName" else "source:$quotedName lang:$lang"
}

/** Whether [query] only says which source or language entries come from, which other sources can't be searched for. */
internal fun namesOnlySource(query: String): Boolean = QueryNode.from(query).namesOnlySource()

private fun QueryNode.namesOnlySource(): Boolean = when (this) {
    is AndNode -> children.all { it.namesOnlySource() }
    is OrNode -> children.all { it.namesOnlySource() }
    is ExactSourceQueryNode -> true
    is FieldQueryNode -> field in SOURCE_FIELDS
    else -> false
}

/** The library search fields that describe the source an entry comes from. */
internal val SOURCE_FIELDS = setOf(EntryField.SOURCE, EntryField.SOURCE_ID, EntryField.LANGUAGE)
