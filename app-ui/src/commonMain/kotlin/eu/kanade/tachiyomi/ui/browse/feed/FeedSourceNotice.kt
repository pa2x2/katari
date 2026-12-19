package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Newsmode
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import eu.kanade.domain.source.model.SourceFeed
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What [feed] says above its items about the feeds its source offers: that the source no longer offers it, with
 * [onRemove], while its items stay readable; or that the source has feeds of its own, with [onSeeFeeds], until
 * [onClose] closes the note for this feed.
 */
@Composable
internal fun FeedSourceNotice(
    feed: SourceFeed,
    sourceName: String,
    state: FeedsViewModel.State,
    onRemove: () -> Unit,
    onSeeFeeds: () -> Unit,
    onClose: () -> Unit,
) {
    when {
        state.isWithdrawn(feed) -> NoticeCard(
            text = stringResource(MR.strings.browse_feed_withdrawn, sourceName),
            tone = NoticeTone.Warning,
            actionLabel = stringResource(MR.strings.action_remove),
            onAction = onRemove,
        )
        state.tellsOfSourceFeeds(feed) -> NoticeCard(
            text = stringResource(MR.strings.browse_feed_source_has_feeds, sourceName),
            tone = NoticeTone.Info,
            icon = MaterialSymbols.Rounded.Newsmode,
            actionLabel = stringResource(MR.strings.browse_feed_see_feeds),
            onAction = onSeeFeeds,
            dismissLabel = stringResource(MR.strings.action_close),
            onDismiss = onClose,
        )
    }
}
