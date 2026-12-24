package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.entry.ui.cover.toGridCoverType
import app.katari.entry.ui.grid.CommonEntryItemDefaults
import app.katari.entry.ui.grid.EntryComfortableGridItem
import app.katari.presentation.kit.focus.OneTabStop
import app.katari.presentation.kit.layout.coverShelfWidth
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchItem
import tachiyomi.domain.entry.model.EntryCover
import tachiyomi.domain.entry.model.asEntryCover
import tachiyomi.domain.library.model.CoverSize
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun GlobalSearchItemCardRow(
    titles: List<GlobalSearchItem>,
    getItem: @Composable (GlobalSearchItem) -> State<GlobalSearchItem>,
    sourceItemOrientation: EntryItemOrientation,
    coverSize: CoverSize,
    showsTypeBadge: Boolean,
    onClick: (GlobalSearchItem) -> Unit,
    onLongClick: (GlobalSearchItem) -> Unit,
) {
    if (titles.isEmpty()) {
        RowGroupNote(stringResource(MR.strings.no_results_found))
        return
    }

    val marks = remember(titles, showsTypeBadge) {
        CatalogCoverMarks.of(titles.map(GlobalSearchItem::entry), showsTypeBadge)
    }
    OneTabStop {
        LazyRow(
            contentPadding = PaddingValues(KatariTheme.spacing.s),
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        ) {
            items(titles) { initialItem ->
                val item by getItem(initialItem)
                GlobalSearchItemCard(
                    item = item,
                    sourceItemOrientation = sourceItemOrientation,
                    coverSize = coverSize,
                    marks = marks,
                    onClick = { onClick(item) },
                    onLongClick = { onLongClick(item) },
                )
            }
        }
    }
}

@Composable
private fun GlobalSearchItemCard(
    item: GlobalSearchItem,
    sourceItemOrientation: EntryItemOrientation,
    coverSize: CoverSize,
    marks: CatalogCoverMarks,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Box(modifier = Modifier.width(coverShelfWidth(coverSize))) {
        EntryComfortableGridItem(
            title = item.displayTitle,
            titleMaxLines = 3,
            coverData = item.toEntryCover(),
            coverType = sourceItemOrientation.toGridCoverType(),
            coverBadgeEnd = { CatalogBadges(item.entry, marks) },
            coverAlpha = if (item.favorite) {
                CommonEntryItemDefaults.BrowseFavoriteCoverAlpha
            } else {
                1f
            },
            onClick = onClick,
            onLongClick = onLongClick,
        )
    }
}

private fun GlobalSearchItem.toEntryCover(): EntryCover {
    return entry.asEntryCover()
}
