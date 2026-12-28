package eu.kanade.tachiyomi.ui.entry.related

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import app.katari.entry.interactions.child.EntryRelatedEntryGroup
import app.katari.entry.ui.cover.toGridCoverType
import app.katari.entry.ui.grid.CommonEntryItemDefaults
import app.katari.entry.ui.grid.EntryComfortableGridItem
import app.katari.entry.ui.grid.EntryCompactGridItem
import app.katari.entry.ui.grid.EntrySpineItem
import app.katari.entry.ui.length.entryByline
import app.katari.presentation.kit.content.BadgeGroup
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.OneTabStop
import app.katari.presentation.kit.layout.CoverGrid
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ShelfBooks
import app.katari.presentation.kit.layout.ShelfGrid
import app.katari.presentation.kit.layout.coverGridCells
import app.katari.presentation.kit.layout.coverListCells
import app.katari.presentation.kit.layout.coverShelfWidth
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.list.CoverRowSlot
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.browse.components.CatalogBadges
import eu.kanade.presentation.browse.components.CatalogCoverMarks
import eu.kanade.presentation.library.components.EntryListItem
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryCover
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** A source's related entries that aren't split into groups, laid out as the source's catalog is. */
@Composable
internal fun RelatedEntryGrid(
    entries: List<Entry>,
    displayMode: LibraryDisplayMode,
    sizing: CoverSizing,
    sourceItemOrientation: EntryItemOrientation,
    showsTypeBadge: Boolean,
    entryState: @Composable (Entry) -> State<Entry>,
    onEntryClick: (Entry) -> Unit,
) {
    val marks = remember(entries, showsTypeBadge) { CatalogCoverMarks.of(entries, showsTypeBadge) }
    if (displayMode == LibraryDisplayMode.List) {
        RowList(contentPadding = PaddingValues(vertical = KatariTheme.spacing.s)) {
            itemsIndexed(entries, key = { _, entry -> "${entry.type}:${entry.id}" }) { index, initialEntry ->
                val entry by entryState(initialEntry)
                RowGroupItem(position = RowGroupPosition.of(index, entries.size)) {
                    EntryListItem(
                        title = entry.displayTitle,
                        coverData = entry.coverData(),
                        coverAlpha = entry.coverAlpha(),
                        badge = { CatalogBadges(entry, marks) },
                        onLongClick = {},
                        onClick = { onEntryClick(entry) },
                    )
                }
            }
        }
        return
    }
    if (displayMode == LibraryDisplayMode.Shelf) {
        ShelfGrid(sizing = sizing, contentPadding = PaddingValues(KatariTheme.spacing.s)) {
            items(entries, key = { "${it.type}:${it.id}" }, contentType = { ShelfBooks }) { initialEntry ->
                val entry by entryState(initialEntry)
                EntrySpineItem(
                    coverData = entry.coverData(),
                    title = entry.displayTitle,
                    onClick = { onEntryClick(entry) },
                    onLongClick = null,
                    faded = entry.favorite,
                    status = if (entry.favorite) stringResource(MR.strings.in_library) else null,
                )
            }
        }
        return
    }
    val gridState = rememberLazyGridState()
    CoverGrid(
        state = gridState,
        columns = if (displayMode == LibraryDisplayMode.ComfortableList) {
            coverListCells()
        } else {
            coverGridCells(sizing.size, wideCovers = sourceItemOrientation == EntryItemOrientation.HORIZONTAL)
        },
        contentPadding = PaddingValues(KatariTheme.spacing.s),
        verticalArrangement = Arrangement.spacedBy(CommonEntryItemDefaults.GridVerticalSpacer),
        horizontalArrangement = Arrangement.spacedBy(CommonEntryItemDefaults.GridHorizontalSpacer),
        sizing = sizing.takeIf { displayMode.usesCoverSize },
    ) {
        items(
            items = entries,
            key = { "${it.type}:${it.id}" },
        ) { initialEntry ->
            val entry by entryState(initialEntry)
            when (displayMode) {
                LibraryDisplayMode.CompactGrid, LibraryDisplayMode.CoverOnlyGrid -> EntryCompactGridItem(
                    title = entry.displayTitle,
                    showsTitle = displayMode == LibraryDisplayMode.CompactGrid,
                    coverData = entry.coverData(),
                    coverType = sourceItemOrientation.toGridCoverType(),
                    coverAlpha = entry.coverAlpha(),
                    coverBadgeEnd = { CatalogBadges(entry, marks) },
                    onLongClick = {},
                    onClick = { onEntryClick(entry) },
                )
                else -> RelatedEntryItem(entry, sourceItemOrientation, marks, onClick = {
                    onEntryClick(entry)
                })
            }
        }
    }
}

/**
 * A source's named groups of related entries, such as sequels and side stories, each a shelf of covers under its title,
 * as wide as the source's cover size. An untitled group among titled ones is headed as related entries in general.
 */
@Composable
internal fun RelatedEntryShelves(
    groups: List<EntryRelatedEntryGroup>,
    sizing: CoverSizing,
    sourceItemOrientation: EntryItemOrientation,
    showsTypeBadge: Boolean,
    entryState: @Composable (Entry) -> State<Entry>,
    onEntryClick: (Entry) -> Unit,
) {
    val coverWidth = coverShelfWidth(sizing.size)
    val marks = remember(groups, showsTypeBadge) {
        CatalogCoverMarks.of(groups.flatMap(EntryRelatedEntryGroup::entries), showsTypeBadge)
    }
    RowList(contentPadding = PaddingValues(vertical = KatariTheme.spacing.s)) {
        itemsIndexed(groups) { index, group ->
            if (index > 0) RowGroupGap()
            RelatedEntryShelf(group, coverWidth, sourceItemOrientation, marks, entryState, onEntryClick)
        }
    }
}

/** One group of related entries as a shelf of covers [coverWidth] wide under its title. */
@Composable
internal fun RelatedEntryShelf(
    group: EntryRelatedEntryGroup,
    coverWidth: Dp,
    sourceItemOrientation: EntryItemOrientation,
    marks: CatalogCoverMarks,
    entryState: @Composable (Entry) -> State<Entry>,
    onEntryClick: (Entry) -> Unit,
) {
    Column {
        RowGroupHeader(text = group.title ?: stringResource(MR.strings.related_entries))
        RowGroupItem(position = RowGroupPosition.Alone) {
            OneTabStop {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(KatariTheme.spacing.s),
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
                ) {
                    items(
                        items = group.entries,
                        key = { "${it.type}:${it.id}" },
                    ) { initialEntry ->
                        val entry by entryState(initialEntry)
                        Box(modifier = Modifier.width(coverWidth)) {
                            RelatedEntryItem(
                                entry,
                                sourceItemOrientation,
                                marks,
                                onClick = { onEntryClick(entry) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A related entry as a row, with who made it and how long it is under its title. */
@Composable
internal fun RelatedEntryRow(
    initialEntry: Entry,
    sourceItemOrientation: EntryItemOrientation,
    marks: CatalogCoverMarks,
    entryState: @Composable (Entry) -> State<Entry>,
    onEntryClick: (Entry) -> Unit,
) {
    val entry by entryState(initialEntry)
    val wide = sourceItemOrientation == EntryItemOrientation.HORIZONTAL
    CoverRow(
        cover = {
            sourceItemOrientation.toGridCoverType()(
                data = entry.coverData(),
                title = entry.displayTitle,
                modifier = Modifier.fillMaxSize().alpha(entry.coverAlpha()),
                frame = CoverFrame.Thumbnail,
            )
        },
        coverSlot = if (wide) CoverRowSlot.Wide else CoverRowSlot.Book,
        onClick = { onEntryClick(entry) },
        trailing = { BadgeGroup { CatalogBadges(entry, marks, showsLength = false) } },
    ) {
        Text(text = entry.displayTitle, role = TextRole.ItemTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        entryByline(entry)?.let {
            Text(text = it, role = TextRole.Supporting, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RelatedEntryItem(
    entry: Entry,
    sourceItemOrientation: EntryItemOrientation,
    marks: CatalogCoverMarks,
    onClick: () -> Unit,
) {
    EntryComfortableGridItem(
        title = entry.displayTitle,
        coverData = entry.coverData(),
        coverType = sourceItemOrientation.toGridCoverType(),
        coverAlpha = entry.coverAlpha(),
        coverBadgeEnd = { CatalogBadges(entry, marks) },
        onLongClick = null,
        onClick = onClick,
    )
}

private fun Entry.coverData() = EntryCover(
    entryId = id,
    sourceId = source,
    isFavorite = favorite,
    url = thumbnailUrl,
    lastModified = coverLastModified,
)

private fun Entry.coverAlpha() = if (favorite) CommonEntryItemDefaults.BrowseFavoriteCoverAlpha else 1f
