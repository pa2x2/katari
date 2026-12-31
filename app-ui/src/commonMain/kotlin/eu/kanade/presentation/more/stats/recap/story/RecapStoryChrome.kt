package eu.kanade.presentation.more.stats.recap.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.KeyboardArrowLeft
import app.katari.icons.materialsymbols.automirroredrounded.KeyboardArrowRight
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.MoreVert
import app.katari.icons.materialsymbols.rounded.RestartAlt
import app.katari.icons.materialsymbols.rounded.Share
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.chartBar
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.StoryPalette
import app.katari.presentation.kit.theme.StoryTheme
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/*
 * The controls around a recap story. They sit inside the story's StoryTheme, so they take the current page's colours.
 */

/**
 * One bar per page: pages already seen are full, the current one fills as it plays.
 *
 * @param progress how far the current page has played, read on every frame while drawing only.
 */
@Composable
internal fun RecapProgressBars(
    count: Int,
    index: Int,
    progress: () -> Float,
    palette: StoryPalette,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
        modifier = modifier.fillMaxWidth().height(StoryMetrics.progressHeight),
    ) {
        repeat(count) { page ->
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .chartBar()
                    .background(palette.inkTrack)
                    .drawBehind {
                        val filled = when {
                            page < index -> 1f
                            page == index -> progress().coerceIn(0f, 1f)
                            else -> 0f
                        }
                        drawRect(palette.ink, size = size.copy(width = size.width * filled))
                    },
            )
        }
    }
}

/**
 * @param title null leaves it out, where the bar lies over the page.
 * @param pageButtons what acts on the story itself while it needs a button, ahead of the menu.
 */
@Composable
internal fun RecapTopBar(
    title: String?,
    pageButtons: @Composable () -> Unit,
    onMore: () -> Unit,
    onClose: () -> Unit,
    moreMenu: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(StoryMetrics.topBarHeight),
    ) {
        if (title != null) {
            Text(
                text = title,
                tone = ContentTone.Secondary,
                modifier = Modifier.weight(1f).padding(start = KatariTheme.spacing.l),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        pageButtons()
        Box {
            IconButton(
                icon = MaterialSymbols.Rounded.MoreVert,
                contentDescription = stringResource(MR.strings.action_menu),
                onClick = onMore,
            )
            moreMenu()
        }
        IconButton(
            icon = MaterialSymbols.Rounded.Close,
            contentDescription = stringResource(MR.strings.action_close),
            onClick = onClose,
        )
    }
}

/** Plays a story on that Space paused, which nothing else on the page would show. */
@Composable
internal fun RecapPlayButton(onClick: () -> Unit) {
    IconButton(
        icon = MaterialSymbols.RoundedFilled.PlayArrow,
        contentDescription = stringResource(MR.strings.action_play),
        onClick = onClick,
        shortcut = recapPlayPauseShortcut(),
    )
}

/** Turn the pages for someone who can't press the page itself, as with a screen reader. */
@Composable
internal fun RecapTurnButtons(canGoBack: Boolean, canGoForward: Boolean, onTurn: (by: Int) -> Unit) {
    IconButton(
        icon = MaterialSymbols.AutoMirroredRounded.KeyboardArrowLeft,
        contentDescription = stringResource(MR.strings.action_previous_page),
        onClick = { onTurn(-1) },
        enabled = canGoBack,
    )
    IconButton(
        icon = MaterialSymbols.AutoMirroredRounded.KeyboardArrowRight,
        contentDescription = stringResource(MR.strings.action_next_page),
        onClick = { onTurn(1) },
        enabled = canGoForward,
    )
}

/**
 * Share for any page, where the platform can share; on the last page also a way to watch the story again.
 *
 * @param isShort leaves the buttons their icons only, as a low window has room beside the page but none below it.
 * @param isBook keeps them to the corner of the right page, clear of the fold.
 */
@Composable
internal fun RecapBottomBar(
    palette: StoryPalette,
    isLastPage: Boolean,
    isShort: Boolean,
    isBook: Boolean,
    canReplay: Boolean,
    onShare: (() -> Unit)?,
    onReplay: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(
            KatariTheme.spacing.m,
            if (isLastPage && !isShort && !isBook) Alignment.CenterHorizontally else Alignment.End,
        ),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(StoryMetrics.controlsHeight)
            .padding(horizontal = KatariTheme.spacing.s),
    ) {
        if (isLastPage) {
            if (onShare != null && !isShort) {
                Button(
                    label = stringResource(MR.strings.action_share),
                    onClick = onShare,
                    icon = MaterialSymbols.Rounded.Share,
                )
            }
            if (canReplay) {
                if (isShort) {
                    IconButton(
                        icon = MaterialSymbols.Rounded.RestartAlt,
                        contentDescription = stringResource(MR.strings.action_watch_again),
                        onClick = onReplay,
                    )
                } else {
                    // Its fill is a step from the page's colour, which on a book's right page is the shade.
                    StoryTheme(if (isBook) palette.copy(background = palette.shade) else palette) {
                        Button(
                            label = stringResource(MR.strings.action_watch_again),
                            onClick = onReplay,
                            style = ButtonStyle.Tonal,
                        )
                    }
                }
            }
        }
        if (onShare != null && (isShort || !isLastPage)) {
            IconButton(
                icon = MaterialSymbols.Rounded.Share,
                contentDescription = stringResource(MR.strings.action_share),
                onClick = onShare,
            )
        }
    }
}
