package eu.kanade.tachiyomi.ui.browse.feed.switcher

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Add
import app.katari.icons.materialsymbols.rounded.Check
import app.katari.icons.materialsymbols.rounded.DragHandle
import app.katari.icons.materialsymbols.rounded.KeyboardArrowUp
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.LogoSize
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.sheet.Popover
import app.katari.presentation.kit.sheet.PopoverAnchor
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.domain.source.model.SourceFeed
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.model.SourceFeedSummary
import eu.kanade.tachiyomi.ui.browse.feed.feedSummaryMark
import eu.kanade.tachiyomi.ui.browse.feed.rememberFeedLabel
import kotlinx.collections.immutable.ImmutableMap
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The feed switcher shown from the context chip at [anchor] in immersive mode, with the actions the feed bar would
 * offer.
 */
@Composable
internal fun FeedPickerPopover(
    anchor: PopoverAnchor?,
    feeds: List<SourceFeed>,
    selectedFeedId: String,
    sourceFor: (Long) -> Source?,
    presetFor: (SourceFeed) -> SourceFeedPreset?,
    summaries: ImmutableMap<String, SourceFeedSummary>,
    canJumpToNewest: Boolean,
    onSelect: (String) -> Unit,
    onRefresh: () -> Unit,
    onJumpToNewest: () -> Unit,
    onAddFeed: () -> Unit,
    onManageFeeds: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    Popover(anchor = anchor, onDismissRequest = onDismissRequest) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetHeader(title = stringResource(MR.strings.feeds))
            RowGroup {
                row {
                    SettingsRow(
                        title = stringResource(MR.strings.action_refresh),
                        icon = MaterialSymbols.Rounded.Refresh,
                        onClick = onRefresh,
                    )
                }
                if (canJumpToNewest) {
                    row {
                        SettingsRow(
                            title = stringResource(MR.strings.action_move_to_top),
                            icon = MaterialSymbols.Rounded.KeyboardArrowUp,
                            onClick = onJumpToNewest,
                        )
                    }
                }
            }
            RowGroupGap()
            // Feeds whose source or preset is gone are left out until they come back.
            val shownFeeds = feeds.mapNotNull { feed ->
                val source = sourceFor(feed.sourceId) ?: return@mapNotNull null
                val preset = presetFor(feed) ?: return@mapNotNull null
                Triple(feed, source, preset)
            }
            RowList(modifier = Modifier.weight(1f, fill = false)) {
                itemsIndexed(shownFeeds, key = { _, (feed) -> feed.id }) { index, (feed, source, preset) ->
                    RowGroupItem(position = RowGroupPosition.of(index, shownFeeds.size)) {
                        val label = rememberFeedLabel(feed, source, preset)
                        SettingsRow(
                            title = label.title,
                            subtitle = label.subtitle,
                            subtitleMaxLines = 1,
                            leading = {
                                LocalAppUiGraph.current.sourceRows.Icon(
                                    source = source,
                                    size = LogoSize.Compact,
                                    modifier = Modifier,
                                )
                            },
                            trailing = {
                                feedSummaryMark(summaries[feed.id])?.invoke()
                                if (feed.id == selectedFeedId) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.Check,
                                        contentDescription = stringResource(MR.strings.selected),
                                        tone = ContentTone.Primary,
                                    )
                                }
                            },
                            onClick = { onSelect(feed.id) },
                        )
                    }
                }
            }
            RowGroupGap()
            RowGroup {
                row {
                    SettingsRow(
                        title = stringResource(MR.strings.browse_feed_add),
                        icon = MaterialSymbols.Rounded.Add,
                        onClick = onAddFeed,
                    )
                }
                row {
                    SettingsRow(
                        title = stringResource(MR.strings.browse_manage_feeds),
                        icon = MaterialSymbols.Rounded.DragHandle,
                        onClick = onManageFeeds,
                    )
                }
            }
            RowGroupGap()
        }
    }
}
