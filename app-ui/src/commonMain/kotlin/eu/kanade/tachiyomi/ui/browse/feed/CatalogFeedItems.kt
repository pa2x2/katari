package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.CoverBacking
import app.katari.presentation.kit.content.coverFrame
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.presentation.browse.components.CatalogBadges
import eu.kanade.presentation.entry.components.toGridCoverType
import eu.kanade.presentation.library.components.CommonEntryItemDefaults
import eu.kanade.presentation.library.components.EntryComfortableGridItem
import eu.kanade.presentation.library.components.EntryCompactGridItem
import eu.kanade.presentation.library.components.EntryListItem
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import eu.kanade.presentation.entry.components.EntryCover as CoverType

/**
 * A feed's items in each display mode, with a placeholder of the same shape while an entry is still loading. A release
 * names its chapters under the title and when it came out on the cover, or after the chapters in a list.
 */
@Composable
internal fun CatalogFeedListItem(
    ref: FeedItemRef,
    viewModel: FeedViewModel<FeedListItem>,
    showsTypeBadge: Boolean,
    onItemClick: (FeedListItem) -> Unit,
    onItemLongClick: (FeedListItem) -> Unit,
    itemMenu: @Composable (FeedListItem) -> Unit,
) {
    val feedItem = rememberFeedItem(ref, viewModel)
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
                CatalogBadges(isFavorite = item.favorite, entryType = item.entryType.takeIf { showsTypeBadge })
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
    showsTypeBadge: Boolean,
    onItemClick: (FeedListItem) -> Unit,
    onItemLongClick: (FeedListItem) -> Unit,
    itemMenu: @Composable (FeedListItem) -> Unit,
) {
    val feedItem = rememberFeedItem(ref, viewModel)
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
                CatalogBadges(isFavorite = item.favorite, entryType = item.entryType.takeIf { showsTypeBadge })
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
    showsTypeBadge: Boolean,
    onItemClick: (FeedListItem) -> Unit,
    onItemLongClick: (FeedListItem) -> Unit,
    itemMenu: @Composable (FeedListItem) -> Unit,
) {
    val feedItem = rememberFeedItem(ref, viewModel)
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
                CatalogBadges(isFavorite = item.favorite, entryType = item.entryType.takeIf { showsTypeBadge })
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
): FeedListItem? {
    return remember(ref, viewModel) { viewModel.itemState(ref) }.collectAsState().value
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
