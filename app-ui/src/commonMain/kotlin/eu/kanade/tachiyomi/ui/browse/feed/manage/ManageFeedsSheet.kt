package eu.kanade.tachiyomi.ui.browse.feed.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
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
import app.katari.presentation.kit.feedback.MessageAction
import app.katari.presentation.kit.feedback.rememberScreenMessages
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
 * Reorders, enables, renames and removes feeds. A removal can be undone from the message it shows, which stays when the
 * sheet closes. A feed whose source is unavailable says why in place of its switch, with [onTurnOn] where its source is
 * turned off, and Install where it isn't installed ([notInstalledSourceFix]). A feed its source no longer offers
 * ([isWithdrawn]) says so, with Remove.
 */
@Composable
internal fun ManageFeedsSheet(
    feeds: List<SourceFeed>,
    sourceFor: (Long) -> Source?,
    presetFor: (SourceFeed) -> SourceFeedPreset?,
    unavailableSource: (SourceFeed) -> UnavailableFeedSource?,
    isWithdrawn: (SourceFeed) -> Boolean,
    onTurnOn: (TurnedOffSource) -> Unit,
    onReorder: (fromFeedId: String, toFeedId: String) -> Unit,
    onToggle: (feedId: String, enabled: Boolean) -> Unit,
    onRename: (SourceFeed) -> Unit,
    onRemove: suspend (feedId: String) -> BrowseFeedService.RemovedFeed?,
    onRestore: (BrowseFeedService.RemovedFeed) -> Unit,
    onAddFeed: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(MR.strings.browse_feed_removed)
    val undoLabel = stringResource(MR.strings.action_undo)
    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(
        listState,
        PaddingValues(vertical = KatariTheme.spacing.s),
    ) { from, to ->
        onReorder(from.key as String, to.key as String)
    }

    val shownFeeds = feeds.mapNotNull { feed ->
        val unavailable = unavailableSource(feed)
        val source = sourceFor(feed.sourceId) ?: unavailable?.source ?: return@mapNotNull null
        val preset = presetFor(feed) ?: return@mapNotNull null
        ShownFeed(feed, source, preset, unavailable, withdrawn = unavailable == null && isWithdrawn(feed))
    }

    Sheet(onDismissRequest = onDismissRequest) {
        val messages = rememberScreenMessages()
        val removeFeed: (String) -> Unit = { feedId ->
            scope.launch {
                val removed = onRemove(feedId) ?: return@launch
                messages.show(removedMessage, action = MessageAction(undoLabel) { onRestore(removed) })
            }
        }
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
                            withdrawn = shown.withdrawn,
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
    val withdrawn: Boolean,
)

@Composable
private fun ReorderableCollectionItemScope.ManageFeedRow(
    feed: SourceFeed,
    source: Source,
    preset: SourceFeedPreset,
    unavailable: UnavailableFeedSource?,
    withdrawn: Boolean,
    onTurnOn: (TurnedOffSource) -> Unit,
    onToggle: (Boolean) -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
    position: ReorderPosition,
) {
    val label = rememberFeedLabel(feed, source, preset)
    val notInstalledFix = (unavailable as? UnavailableFeedSource.NotInstalled)?.let { notInstalledSourceFix(source.id) }
    // A right-click on the row opens what its ⋮ menu holds
    ContextMenuBox(menu = { close -> ManageFeedMenuItems(close, onRename, onRemove, position) }) {
        SettingsRow(
            title = label.title,
            modifier = Modifier.dragsWithMouse(this),
            subtitle = label.subtitle,
            // The reason a feed is unavailable keeps a line of its own where the subtitle leaves it no room
            subtitleMaxLines = if (unavailable == null && !withdrawn) 1 else 2,
            subtitleState = when (unavailable) {
                null -> if (withdrawn) {
                    TonedSpan(
                        stringResource(MR.strings.browse_feed_withdrawn, source.name),
                        tone = ContentTone.Warning,
                        keepWhole = true,
                    )
                } else {
                    null
                }
                is UnavailableFeedSource.TurnedOff ->
                    TonedSpan(turnedOffText(unavailable), tone = ContentTone.Warning, keepWhole = true)
                is UnavailableFeedSource.NotInstalled -> notInstalledFix?.state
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
                    null -> if (withdrawn) {
                        Button(
                            label = stringResource(MR.strings.action_remove),
                            onClick = onRemove,
                            style = ButtonStyle.Text,
                            size = ButtonSize.Small,
                        )
                    } else {
                        Switch(checked = feed.enabled, onCheckedChange = onToggle)
                    }
                    is UnavailableFeedSource.TurnedOff -> Button(
                        label = stringResource(MR.strings.action_turn_on),
                        onClick = { onTurnOn(unavailable.turnedOff) },
                        style = ButtonStyle.Text,
                        size = ButtonSize.Small,
                    )
                    is UnavailableFeedSource.NotInstalled -> notInstalledFix?.install?.let { install ->
                        Button(
                            label = stringResource(MR.strings.action_install),
                            onClick = install,
                            style = ButtonStyle.Text,
                            size = ButtonSize.Small,
                        )
                    }
                }
                OverflowMenu { close -> ManageFeedMenuItems(close, onRename, onRemove, position) }
            },
        )
    }
}

@Composable
private fun turnedOffText(unavailable: UnavailableFeedSource.TurnedOff): String = stringResource(
    if (unavailable.turnedOff.sourceOff) MR.strings.source_turned_off else MR.strings.source_language_turned_off,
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
        label = stringResource(MR.strings.action_remove),
        icon = MaterialSymbols.Rounded.Delete,
        onClick = {
            close()
            onRemove()
        },
    )
    DropdownMenuDivider()
    ReorderMenuItems(position)
}
