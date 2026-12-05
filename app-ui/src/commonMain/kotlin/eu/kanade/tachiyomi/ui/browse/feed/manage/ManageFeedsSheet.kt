package eu.kanade.tachiyomi.ui.browse.feed.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Add
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.LogoSize
import app.katari.presentation.kit.control.Switch
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.feedback.SnackbarResult
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.ReorderMenuItems
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.dragsWithMouse
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.menu.OverflowMenu
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.ui.choice.MenuSyncHeader
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.domain.source.model.SourceFeed
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.service.BrowseFeedService
import eu.kanade.tachiyomi.ui.browse.feed.rememberFeedLabel
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Reorders, enables, renames and removes feeds. A removal can be undone from the snackbar it shows. */
@Composable
internal fun ManageFeedsSheet(
    feeds: List<SourceFeed>,
    sourceFor: (Long) -> Source?,
    presetFor: (SourceFeed) -> SourceFeedPreset?,
    onReorder: (fromFeedId: String, toFeedId: String) -> Unit,
    onToggle: (feedId: String, enabled: Boolean) -> Unit,
    onRename: (SourceFeed) -> Unit,
    onRemove: suspend (feedId: String) -> BrowseFeedService.RemovedFeed?,
    onRestore: suspend (BrowseFeedService.RemovedFeed) -> Unit,
    onAddFeed: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val removedMessage = stringResource(MR.strings.browse_feed_removed)
    val undoLabel = stringResource(MR.strings.action_undo)
    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(
        listState,
        PaddingValues(vertical = KatariTheme.spacing.s),
    ) { from, to ->
        onReorder(from.key as String, to.key as String)
    }

    val removeFeed: (String) -> Unit = { feedId ->
        scope.launch {
            onRemove(feedId)?.let { removed ->
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = removedMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) onRestore(removed)
            }
        }
    }

    // Feeds whose source or preset is gone are left out until they come back.
    val shownFeeds = feeds.mapNotNull { feed ->
        val source = sourceFor(feed.sourceId) ?: return@mapNotNull null
        val preset = presetFor(feed) ?: return@mapNotNull null
        ShownFeed(feed, source, preset)
    }

    Sheet(onDismissRequest = onDismissRequest, snackbarHostState = snackbarHostState) {
        Column {
            SheetHeader(title = stringResource(MR.strings.browse_manage_feeds))
            MenuSyncHeader(MenuSettings.SAVED_FEEDS)
            RowList(
                state = listState,
                modifier = Modifier.weight(1f, fill = false),
                contentPadding = PaddingValues(vertical = KatariTheme.spacing.s),
            ) {
                itemsIndexed(items = shownFeeds, key = { _, shown -> shown.feed.id }) { index, shown ->
                    ReorderableItem(state = reorderableState, key = shown.feed.id) { isDragging ->
                        RowGroupItem(
                            position = RowGroupPosition.of(index, shownFeeds.size),
                            lifted = isDragging,
                        ) {
                            ManageFeedRow(
                                feed = shown.feed,
                                source = shown.source,
                                preset = shown.preset,
                                onToggle = { onToggle(shown.feed.id, it) },
                                onRename = { onRename(shown.feed) },
                                onRemove = { removeFeed(shown.feed.id) },
                                position = ReorderPosition(index, shownFeeds.size) { to ->
                                    onReorder(shown.feed.id, shownFeeds[to].feed.id)
                                },
                            )
                        }
                    }
                }
            }
            RowGroup {
                row {
                    SettingsRow(
                        title = stringResource(MR.strings.browse_feed_add),
                        icon = MaterialSymbols.Rounded.Add,
                        onClick = onAddFeed,
                    )
                }
            }
            RowGroupGap()
        }
    }
}

private class ShownFeed(val feed: SourceFeed, val source: Source, val preset: SourceFeedPreset)

@Composable
private fun ReorderableCollectionItemScope.ManageFeedRow(
    feed: SourceFeed,
    source: Source,
    preset: SourceFeedPreset,
    onToggle: (Boolean) -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
    position: ReorderPosition,
) {
    val label = rememberFeedLabel(feed, source, preset)
    // A right-click on the row opens what its ⋮ menu holds
    ContextMenuBox(menu = { close -> ManageFeedMenuItems(close, onRename, onRemove, position) }) {
        SettingsRow(
            title = label.title,
            modifier = Modifier.dragsWithMouse(this),
            subtitle = label.subtitle,
            subtitleMaxLines = 1,
            leading = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReorderHandle(Modifier.draggableHandle(), position = position)
                    LocalAppUiGraph.current.sourceRows.Icon(
                        source = source,
                        size = LogoSize.Compact,
                        modifier = Modifier,
                    )
                }
            },
            trailing = {
                Switch(checked = feed.enabled, onCheckedChange = onToggle)
                OverflowMenu { close -> ManageFeedMenuItems(close, onRename, onRemove, position) }
            },
        )
    }
}

@Composable
private fun ManageFeedMenuItems(
    close: () -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
    position: ReorderPosition,
) {
    DropdownMenuItem(
        label = stringResource(MR.strings.browse_feed_rename),
        icon = MaterialSymbols.Rounded.Edit,
        onClick = {
            close()
            onRename()
        },
    )
    DropdownMenuItem(
        label = stringResource(MR.strings.action_delete),
        icon = MaterialSymbols.Rounded.Delete,
        onClick = {
            close()
            onRemove()
        },
    )
    DropdownMenuDivider()
    ReorderMenuItems(position)
}
