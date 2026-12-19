package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.DoneAll
import app.katari.icons.materialsymbols.rounded.Error
import app.katari.icons.materialsymbols.rounded.UnfoldMore
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.MessageRow
import app.katari.presentation.kit.list.MarkerLine
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.surface.Card
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.util.SourceErrorPresentation
import eu.kanade.tachiyomi.ui.browse.feed.timeline.ListingFeedPages
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What a gap row shows: pages still loading into it, why the last page failed, or that pages are left to load. */
internal sealed interface FeedGapStatus {
    data class Loading(val pagesLoaded: Int) : FeedGapStatus

    /** [signIn] opens the source's sign-in page, when signing in is what the load needs. */
    data class Failed(val message: String, val signIn: (() -> Unit)?) : FeedGapStatus
    data object Idle : FeedGapStatus
}

/** The row between items a refresh loaded and older items it did not reach, spanning the feed's width. */
@Composable
internal fun FeedGapRow(
    status: FeedGapStatus,
    onLoad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FeedBoundaryCard(
        title = when (status) {
            is FeedGapStatus.Loading -> stringResource(MR.strings.browse_feed_loading_newer_items)
            is FeedGapStatus.Failed -> stringResource(MR.strings.browse_feed_gap_failed)
            FeedGapStatus.Idle -> stringResource(MR.strings.browse_feed_gap_title)
        },
        summary = when (status) {
            is FeedGapStatus.Loading -> stringResource(
                MR.strings.browse_feed_gap_progress,
                status.pagesLoaded,
                ListingFeedPages.CATCH_UP_PAGE_LIMIT,
            )
            is FeedGapStatus.Failed -> status.message
            FeedGapStatus.Idle -> stringResource(
                MR.strings.browse_feed_gap_summary,
                ListingFeedPages.CATCH_UP_PAGE_LIMIT,
            )
        },
        leading = {
            when (status) {
                is FeedGapStatus.Loading -> LoadingIndicator(modifier = Modifier.size(KatariTheme.sizes.icon))
                is FeedGapStatus.Failed -> Icon(
                    imageVector = MaterialSymbols.Rounded.Error,
                    contentDescription = null,
                    tone = ContentTone.Error,
                )
                FeedGapStatus.Idle -> Icon(
                    imageVector = MaterialSymbols.Rounded.UnfoldMore,
                    contentDescription = null,
                    tone = ContentTone.Secondary,
                )
            }
        },
        controls = when (status) {
            is FeedGapStatus.Loading -> null
            is FeedGapStatus.Failed -> {
                { FeedRetryControls(onRetry = onLoad, onSignIn = status.signIn) }
            }
            FeedGapStatus.Idle -> {
                {
                    Button(
                        label = stringResource(MR.strings.browse_feed_gap_load),
                        onClick = onLoad,
                        style = ButtonStyle.Tonal,
                    )
                }
            }
        },
        modifier = modifier,
    )
}

/** What the immersive view shows past a feed's last item: older items loading, why they failed, or the feed's end. */
@Composable
internal fun FeedEndPage(
    state: FeedViewModel.State,
    feedName: String,
    errors: SourceErrorPresentation,
    onRetry: () -> Unit,
    onWebViewClick: (() -> Unit)?,
    onMoveToTop: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.padding(horizontal = KatariTheme.spacing.l), contentAlignment = Alignment.Center) {
        val appendError = state.appendError
        when {
            appendError != null && !state.isAppending -> FeedBoundaryCard(
                title = stringResource(MR.strings.browse_feed_load_more_failed),
                summary = errors.message(appendError),
                leading = {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Error,
                        contentDescription = null,
                        tone = ContentTone.Error,
                    )
                },
                controls = {
                    val signIn = errors.signIn(appendError)
                    if (signIn == null) {
                        onWebViewClick?.let {
                            Button(
                                label = stringResource(MR.strings.action_open_in_web_view),
                                onClick = it,
                                style = ButtonStyle.Text,
                            )
                        }
                    }
                    FeedRetryControls(onRetry = onRetry, onSignIn = signIn)
                },
            )
            state.isAppending || state.nextPageKey != null -> LoadingIndicator()
            else -> FeedBoundaryCard(
                title = stringResource(MR.strings.browse_feed_end),
                summary = feedName,
                leading = {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.DoneAll,
                        contentDescription = null,
                        tone = ContentTone.Secondary,
                    )
                },
                controls = {
                    Button(
                        label = stringResource(MR.strings.action_move_to_top),
                        onClick = onMoveToTop,
                        style = ButtonStyle.Text,
                    )
                    Button(
                        label = stringResource(MR.strings.action_refresh),
                        onClick = onRefresh,
                        style = ButtonStyle.Tonal,
                    )
                },
            )
        }
    }
}

@Composable
private fun FeedBoundaryCard(
    title: String,
    summary: String?,
    leading: @Composable () -> Unit,
    controls: (@Composable RowScope.() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = KatariTheme.spacing.xs),
        container = SurfaceContainer.High,
    ) {
        MessageRow(
            message = {
                Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs)) {
                    Text(text = title, role = TextRole.ItemTitle)
                    summary?.let { Text(text = it, role = TextRole.Supporting, tone = ContentTone.Secondary) }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = KatariTheme.spacing.s),
            leading = leading,
            controls = controls,
        )
    }
}

/** The line above the newest item the reader had already seen, spanning the feed's width. */
@Composable
internal fun FeedSeenDivider(modifier: Modifier = Modifier) {
    MarkerLine(
        text = stringResource(MR.strings.browse_feed_seen_before),
        modifier = modifier.padding(vertical = KatariTheme.spacing.xs),
        tone = ContentTone.Secondary,
    )
}

/**
 * Shown at the end of the feed when loading older items failed, in place of the loading indicator. [onWebViewClick]
 * opens the source's site, where a check that blocks the app, such as Cloudflare's, can be passed.
 */
@Composable
internal fun FeedAppendErrorRow(
    message: String,
    onRetry: () -> Unit,
    onWebViewClick: (() -> Unit)?,
    onSignIn: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    MessageRow(
        message = { Text(text = message, role = TextRole.Supporting, tone = ContentTone.Secondary) },
        modifier = modifier.fillMaxWidth(),
    ) {
        // Signing in opens the source's site as well, at the page that asks for it
        if (onSignIn == null) {
            onWebViewClick?.let {
                Button(
                    label = stringResource(MR.strings.action_open_in_web_view),
                    onClick = it,
                    style = ButtonStyle.Text,
                )
            }
        }
        Button(label = stringResource(MR.strings.action_retry), onClick = onRetry, style = ButtonStyle.Text)
        onSignIn?.let {
            Button(label = stringResource(MR.strings.action_sign_in), onClick = it, style = ButtonStyle.Text)
        }
    }
}

/** A failed load's main action: retrying it, or signing in first when [onSignIn] says the source needs that. */
@Composable
private fun FeedRetryControls(onRetry: () -> Unit, onSignIn: (() -> Unit)?) {
    if (onSignIn == null) {
        Button(label = stringResource(MR.strings.action_retry), onClick = onRetry, style = ButtonStyle.Tonal)
    } else {
        Button(label = stringResource(MR.strings.action_retry), onClick = onRetry, style = ButtonStyle.Text)
        Button(label = stringResource(MR.strings.action_sign_in), onClick = onSignIn, style = ButtonStyle.Tonal)
    }
}

/** The line under a feed's last item once it has nothing older to load. */
@Composable
internal fun FeedEndLine(modifier: Modifier = Modifier) {
    MarkerLine(
        text = stringResource(MR.strings.browse_feed_end),
        modifier = modifier.padding(vertical = KatariTheme.spacing.m),
        tone = ContentTone.Secondary,
    )
}
