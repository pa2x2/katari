package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.CoverBacking
import app.katari.presentation.kit.content.coverFrame
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.presentation.browse.components.CatalogBadges
import eu.kanade.presentation.browse.components.CatalogCoverMarks
import eu.kanade.presentation.entry.components.toGridCoverType
import eu.kanade.presentation.library.components.CommonEntryItemDefaults
import eu.kanade.presentation.library.components.EntryComfortableGridItem
import eu.kanade.presentation.library.components.EntryCompactGridItem
import eu.kanade.presentation.library.components.EntryListItem
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import eu.kanade.tachiyomi.ui.browse.catalog.entry
import tachiyomi.domain.entry.model.Entry
import eu.kanade.presentation.entry.components.EntryCover as CoverType

/**
 * What the covers of a feed tell apart. A feed's items load one by one as they scroll into view, so its series are
 * marked from the first title on that is always one chapter.
 */
@Stable
internal class FeedCoverMarks(showsTypeBadge: Boolean) {
    var shown by mutableStateOf(CatalogCoverMarks(type = showsTypeBadge, series = false))
        private set

    fun onLoaded(entry: Entry) {
        if (entry.singleChapter) shown = shown.copy(series = true)
    }
}

/**
 * A feed's items in each display mode, with a placeholder of the same shape while an entry is still loading. A release
 * names its chapters under the title and when it came out on the cover, or after the chapters in a list.
 */
@Composable
internal fun CatalogFeedListItem(
    ref: FeedItemRef,
    viewModel: FeedViewModel<FeedListItem>,
    marks: FeedCoverMarks,
    onItemClick: (FeedListItem) -> Unit,
    onItemLongClick: (FeedListItem) -> Unit,
    itemMenu: @Composable (FeedListItem) -> Unit,
) {
    val feedItem = rememberFeedItem(ref, viewModel, marks)
    val item = feedItem?.entry
    if (item == null) {
        CatalogFeedListItemPlaceholder()
        return
    }

    Box {
        EntryListItem(
            title = item.title,
            subtitle = listOfNotNull(feedItem.releaseName(), feedItem.publishedAgo(abbreviated = false))
                .joinToString(" · ")
                .ifEmpty { null },
            coverData = item.cover,
            coverAlpha = feedItem.coverAlpha(),
            badge = {
                CatalogBadges(item.entry, marks.shown)
            },
            onLongClick = { onItemLongClick(feedItem) },
            onClick = { onItemClick(feedItem) },
        )
        itemMenu(feedItem)
    }
}

@Composable
internal fun CatalogFeedCompactGridItem(
    ref: FeedItemRef,
    viewModel: FeedViewModel<FeedListItem>,
    sourceItemOrientation: EntryItemOrientation,
    showTitle: Boolean,
    marks: FeedCoverMarks,
    onItemClick: (FeedListItem) -> Unit,
    onItemLongClick: (FeedListItem) -> Unit,
    itemMenu: @Composable (FeedListItem) -> Unit,
) {
    val feedItem = rememberFeedItem(ref, viewModel, marks)
    val item = feedItem?.entry
    if (item == null) {
        CatalogFeedCompactGridItemPlaceholder(sourceItemOrientation.toGridCoverType())
        return
    }

    Box {
        EntryCompactGridItem(
            title = item.title.takeIf { showTitle },
            subtitle = feedItem.releaseName(),
            coverData = item.cover,
            coverType = sourceItemOrientation.toGridCoverType(),
            coverAlpha = feedItem.coverAlpha(),
            coverBadgeStart = {
                CatalogBadges(item.entry, marks.shown)
            },
            coverBadgeEnd = feedItem.publishedBadge(),
            onLongClick = { onItemLongClick(feedItem) },
            onClick = { onItemClick(feedItem) },
        )
        itemMenu(feedItem)
    }
}

@Composable
internal fun CatalogFeedComfortableGridItem(
    ref: FeedItemRef,
    viewModel: FeedViewModel<FeedListItem>,
    sourceItemOrientation: EntryItemOrientation,
    marks: FeedCoverMarks,
    onItemClick: (FeedListItem) -> Unit,
    onItemLongClick: (FeedListItem) -> Unit,
    itemMenu: @Composable (FeedListItem) -> Unit,
) {
    val feedItem = rememberFeedItem(ref, viewModel, marks)
    val item = feedItem?.entry
    if (item == null) {
        CatalogFeedComfortableGridItemPlaceholder(sourceItemOrientation.toGridCoverType())
        return
    }

    Box {
        EntryComfortableGridItem(
            title = item.title,
            subtitle = feedItem.releaseName(),
            coverData = item.cover,
            coverType = sourceItemOrientation.toGridCoverType(),
            coverAlpha = feedItem.coverAlpha(),
            coverBadgeStart = {
                CatalogBadges(item.entry, marks.shown)
            },
            coverBadgeEnd = feedItem.publishedBadge(),
            onLongClick = { onItemLongClick(feedItem) },
            onClick = { onItemClick(feedItem) },
        )
        itemMenu(feedItem)
    }
}

@Composable
private fun rememberFeedItem(
    ref: FeedItemRef,
    viewModel: FeedViewModel<FeedListItem>,
    marks: FeedCoverMarks,
): FeedListItem? {
    val item = remember(ref, viewModel) { viewModel.itemState(ref) }.collectAsState().value
    LaunchedEffect(item, marks) { item?.let { marks.onLoaded(it.entry.entry) } }
    return item
}

@Composable
private fun CatalogFeedListItemPlaceholder() {
    CoverRow(cover = { CatalogFeedPlaceholderBlock(Modifier.fillMaxSize()) }) {}
}

@Composable
private fun CatalogFeedCompactGridItemPlaceholder(coverType: CoverType) {
    CatalogFeedPlaceholderBlock(
        modifier = Modifier
            .padding(KatariTheme.spacing.xs)
            .fillMaxWidth()
            .aspectRatio(coverType.ratio),
    )
}

@Composable
private fun CatalogFeedComfortableGridItemPlaceholder(coverType: CoverType) {
    Box(
        modifier = Modifier.padding(KatariTheme.spacing.xs),
    ) {
        CatalogFeedPlaceholderBlock(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(coverType.ratio),
        )
    }
}

@Composable
private fun CatalogFeedPlaceholderBlock(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .coverFrame(backing = CoverBacking.Placeholder),
    )
}

// A library entry's cover recedes as Browse's do, as there's nothing new in it; a release of one is new, so only a release
// already read recedes
private fun FeedListItem.coverAlpha(): Float {
    val dimmed = if (isRelease) isReadRelease else entry.favorite
    return if (dimmed) CommonEntryItemDefaults.BrowseFavoriteCoverAlpha else 1f
}

@Composable
private fun FeedListItem.publishedBadge(): (@Composable RowScope.() -> Unit)? {
    val ago = publishedAgo(abbreviated = true) ?: return null
    return { Badge(text = ago) }
}
