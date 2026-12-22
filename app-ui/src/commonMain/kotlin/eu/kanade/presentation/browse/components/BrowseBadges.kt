package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CollectionsBookmark
import app.katari.icons.materialsymbols.rounded.Stacks
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import eu.kanade.presentation.entry.text
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry

@Composable
internal fun InLibraryBadge(enabled: Boolean) {
    if (enabled) {
        Badge(
            icon = MaterialSymbols.Rounded.CollectionsBookmark,
        )
    }
}

/** What the covers of one catalog list tell apart. */
@Immutable
data class CatalogCoverMarks(
    /** The entry type, as [catalogShowsTypeBadge] says. */
    val type: Boolean,
    /** Series, in a list that also has titles that are always one chapter, as a press opens those right away. */
    val series: Boolean,
) {
    companion object {
        fun of(entries: List<Entry>, showsTypeBadge: Boolean) =
            CatalogCoverMarks(type = showsTypeBadge, series = entries.any(Entry::singleChapter))
    }
}

/**
 * The badges of [entry]'s cover in a source's lists: whether it's in the library, what [marks] tells apart, and how long
 * a title is that is always one chapter, unless the list says so elsewhere ([showsLength]).
 */
@Composable
fun CatalogBadges(entry: Entry, marks: CatalogCoverMarks, showsLength: Boolean = true) {
    InLibraryBadge(enabled = entry.favorite)
    if (marks.type) CatalogTypeBadge(entryType = entry.type)
    if (entry.singleChapter) {
        if (showsLength) LengthBadge(entry)
    } else if (marks.series) {
        Badge(icon = MaterialSymbols.Rounded.Stacks, tone = BadgeTone.Neutral)
    }
}

/** How long a title is that is always one chapter, as far as its source says. */
@Composable
internal fun LengthBadge(entry: Entry) {
    entry.length?.let { Badge(text = it.text(), tone = BadgeTone.Neutral) }
}

/**
 * Whether the covers of a source offering [entryTypes] (null when it doesn't say) show their entry type: not when the
 * source has one type, which every cover would repeat, nor while the person hides type badges ([typeBadges]).
 */
fun catalogShowsTypeBadge(entryTypes: Set<EntryType>?, typeBadges: Boolean): Boolean =
    typeBadges && (entryTypes == null || entryTypes.size > 1)
