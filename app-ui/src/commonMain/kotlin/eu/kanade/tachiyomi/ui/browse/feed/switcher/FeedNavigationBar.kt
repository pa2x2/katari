package eu.kanade.tachiyomi.ui.browse.feed.switcher

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.coverlayout.CoverLayoutButton
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Fullscreen
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.navigation.FloatingToolbar
import eu.kanade.domain.source.model.SourceFeed
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.domain.source.model.SourceFeedSummary
import eu.kanade.tachiyomi.ui.browse.feed.FeedViewMode
import kotlinx.collections.immutable.ImmutableMap
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The feed switcher and the view and display buttons, floating over the bottom of the feed's grid. Without
 * [showsSwitcher], where the sidebar lists the feeds, it holds only the buttons.
 */
@Composable
internal fun FeedNavigationBar(
    feeds: List<SourceFeed>,
    selectedFeed: SourceFeed,
    showsSwitcher: Boolean,
    feedListOpen: Boolean,
    onFeedListOpenChange: (Boolean) -> Unit,
    displayMode: LibraryDisplayMode,
    displaySettings: @Composable () -> Unit,
    sourceFor: (Long) -> Source?,
    presetFor: (SourceFeed) -> SourceFeedPreset?,
    summaries: ImmutableMap<String, SourceFeedSummary>,
    immersiveAvailable: Boolean,
    onFeedViewModeChange: (FeedViewMode) -> Unit,
    onFeedSelect: (String) -> Unit,
    onRenameFeed: () -> Unit,
    onAddFeed: () -> Unit,
    onManageFeeds: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FloatingToolbar(modifier = modifier) {
        if (showsSwitcher) {
            FeedSwitcher(
                feeds = feeds,
                selectedFeed = selectedFeed,
                sourceFor = sourceFor,
                presetFor = presetFor,
                summaries = summaries,
                expanded = feedListOpen,
                onExpandedChange = onFeedListOpenChange,
                onFeedSelect = {
                    onFeedListOpenChange(false)
                    onFeedSelect(it)
                },
                onRenameFeed = onRenameFeed,
                onAddFeed = {
                    onFeedListOpenChange(false)
                    onAddFeed()
                },
                onManageFeeds = {
                    onFeedListOpenChange(false)
                    onManageFeeds()
                },
                modifier = Modifier.weight(1f),
            )
        }
        IconButton(
            icon = MaterialSymbols.Rounded.Fullscreen,
            contentDescription = stringResource(MR.strings.browse_enter_immersive),
            onClick = { onFeedViewModeChange(FeedViewMode.Immersive) },
            enabled = immersiveAvailable,
        )
        CoverLayoutButton(displayMode = displayMode, settings = displaySettings)
    }
}
