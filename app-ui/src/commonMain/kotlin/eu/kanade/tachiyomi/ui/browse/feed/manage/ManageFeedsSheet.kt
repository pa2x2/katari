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
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.LogoSize
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.control.Switch
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.feedback.SnackbarResult
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.ReorderMenuItems
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.ReorderableRowGroupItem
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.dragsWithMouse
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.menu.OverflowMenu
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.ui.choice.MenuSyncHeader
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.domain.source.interactor.TurnedOffSource
import eu.kanade.domain.source.model.SourceFeed
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.service.BrowseFeedService
import eu.kanade.tachiyomi.ui.browse.feed.UnavailableFeedSource
import eu.kanade.tachiyomi.ui.browse.feed.rememberFeedLabel
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Reorders, enables, renames and removes feeds. A removal can be undone from the snackbar it shows. A feed whose source
 * is unavailable says why in place of its switch, with [onTurnOn] where its source is turned off.
 */
@Composable
internal fun ManageFeedsSheet(
    feeds: List<SourceFeed>,
    sourceFor: (Long) -> Source?,
    presetFor: (SourceFeed) -> SourceFeedPreset?,
    unavailableSource: (SourceFeed) -> UnavailableFeedSource?,
    onTurnOn: (TurnedOffSource) -> Unit,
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

    val shownFeeds = feeds.mapNotNull { feed ->
        val unavailable = unavailableSource(feed)
        val source = sourceFor(feed.sourceId) ?: unavailable?.source ?: return@mapNotNull null
        val preset = presetFor(feed) ?: return@mapNotNull null
        ShownFeed(feed, source, preset, unavailable)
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
                    ReorderableRowGroupItem(
                        state = reorderableState,
                        key = shown.feed.id,
                        position = RowGroupPosition.of(index, shownFeeds.size),
                    ) {
                        ManageFeedRow(
                            feed = shown.feed,
                            source = shown.source,
                            preset = shown.preset,
                            unavailable = shown.unavailable,
                            onTurnOn = onTurnOn,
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

private class ShownFeed(
    val feed: SourceFeed,
    val source: Source,
    val preset: SourceFeedPreset,
    val unavailable: UnavailableFeedSource?,
)

@Composable
private fun ReorderableCollectionItemScope.ManageFeedRow(
    feed: SourceFeed,
    source: Source,
    preset: SourceFeedPreset,
    unavailable: UnavailableFeedSource?,
    onTurnOn: (TurnedOffSource) -> Unit,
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
            // The reason a feed is unavailable keeps a line of its own where the subtitle leaves it no room
            subtitleMaxLines = if (unavailable == null) 1 else 2,
            subtitleState = unavailable?.let {
                TonedSpan(unavailableText(it), tone = ContentTone.Warning, keepWhole = true)
            },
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
                when (unavailable) {
                    null -> Switch(checked = feed.enabled, onCheckedChange = onToggle)
                    is UnavailableFeedSource.TurnedOff -> Button(
                        label = stringResource(MR.strings.action_turn_on),
                        onClick = { onTurnOn(unavailable.turnedOff) },
                        style = ButtonStyle.Text,
                        size = ButtonSize.Small,
                    )
                    is UnavailableFeedSource.NotInstalled -> Unit
                }
                OverflowMenu { close -> ManageFeedMenuItems(close, onRename, onRemove, position) }
            },
        )
    }
}

@Composable
private fun unavailableText(unavailable: UnavailableFeedSource): String = stringResource(
    when (unavailable) {
        is UnavailableFeedSource.TurnedOff ->
            if (unavailable.turnedOff.sourceOff) MR.strings.source_turned_off else MR.strings.source_language_turned_off
        is UnavailableFeedSource.NotInstalled -> MR.strings.source_missing
    },
)

@Composable
private fun ManageFeedMenuItems(
    close: () -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
    position: ReorderPosition,
) {
    DropdownMenuItem(
        label = stringResource(MR.strings.action_rename),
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
