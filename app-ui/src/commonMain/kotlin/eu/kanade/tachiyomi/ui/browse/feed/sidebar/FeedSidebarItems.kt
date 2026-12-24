package eu.kanade.tachiyomi.ui.browse.feed.sidebar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.presentation.kit.content.LogoSize
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.navigation.SidebarScope
import app.katari.presentation.kit.navigation.SidebarSubItem
import app.katari.ui.di.LocalAppUiGraph
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.tachiyomi.ui.browse.feed.FeedsTab
import eu.kanade.tachiyomi.ui.browse.feed.feedSummaryMark
import eu.kanade.tachiyomi.ui.browse.feed.rememberFeedLabel
import eu.kanade.tachiyomi.ui.browse.feed.switcher.RenameFeedMenuItem

/**
 * The sidebar's Feeds row, drawn by [destination], with the enabled feeds under it. While Feeds is [open] the feed it
 * shows is marked rather than the row; picking a feed opens Feeds at it through [onOpen], and a right-click offers to
 * rename it there.
 */
@Composable
internal fun SidebarScope.FeedSidebarItems(
    open: Boolean,
    onOpen: () -> Unit,
    destination: @Composable (selected: Boolean) -> Unit,
) {
    val viewModel = metroViewModel<FeedSidebarViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shownFeedId by FeedsTab.shownFeedId.collectAsStateWithLifecycle()
    val sourceRows = LocalAppUiGraph.current.sourceRows
    val feeds = state.enabledFeeds
    val markedFeedId = shownFeedId.takeIf { open && feeds.any { it.id == shownFeedId } }

    destination(open && markedFeedId == null)
    feeds.fastForEach { feed ->
        key(feed.id) {
            val source = state.sourceFor(feed.sourceId)
            val preset = state.presetFor(feed)
            if (source != null && preset != null) {
                ContextMenuBox(
                    menu = { close ->
                        RenameFeedMenuItem(close) {
                            FeedsTab.requestRename(feed.id)
                            if (!open) onOpen()
                        }
                    },
                ) {
                    SidebarSubItem(
                        selected = feed.id == markedFeedId,
                        onClick = {
                            FeedsTab.requestFeed(feed.id)
                            onOpen()
                        },
                        label = rememberFeedLabel(feed, source, preset).line,
                        icon = { sourceRows.Icon(source = source, size = LogoSize.Inline, modifier = Modifier) },
                        trailing = feedSummaryMark(state.summaries[feed.id], showsTime = false),
                    )
                }
            }
        }
    }
}
