package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.viewer.missingsource.missingSourceFix
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Public
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.focus.takesOffer
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerProblem
import eu.kanade.tachiyomi.ui.video.player.recovery.VideoProblemAction
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * An episode that couldn't open or stopped with an error, with the actions that may fix it. [failedServers] are the
 * names of the servers it failed on, which the text lists when another server is the way out; [action] opens where
 * the problem is fixed outside the player.
 */
@Composable
internal fun VideoPlayerErrorOverlay(
    problem: VideoPlayerProblem,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenWebView: (() -> Unit)? = null,
    sourceChoice: SourceChoiceAction? = null,
    heading: VideoPlayerHeadingContent? = null,
    failedServers: List<String> = emptyList(),
    action: VideoProblemAction? = null,
    onAction: (VideoProblemAction) -> Unit = {},
) {
    val fix = problem.fixAction()
    val missing = problem.missingSource?.let { missingSourceFix(it, onFixed = onRetry) }
    VideoPlayerProblemFrame(
        title = problemTitle(problem, missing),
        explanation = problemExplanation(
            problem,
            sourceChoice?.choice,
            failedServers,
            action,
            missing = missing,
        ),
        onBack = onBack,
        modifier = modifier,
        heading = heading,
        details = problem.details,
    ) {
        sourceChoice?.let { SourceChoiceButton(it) }
        missing?.action?.let { SourceFixButton(it) }
            ?: action?.let { VideoProblemActionButton(it) { onAction(it) } }
        fix?.let { SourceFixButton(it) }
        onOpenWebView?.takeIf { problem.cause.offersWebView && fix == null }?.let {
            Button(
                label = stringResource(MR.strings.action_open_in_web_view),
                onClick = it,
                style = ButtonStyle.Tonal,
                icon = MaterialSymbols.Rounded.Public,
            )
        }
        // The episode opens by itself once its missing source is back
        if (missing == null) {
            val retry = stringResource(MR.strings.action_retry)
            Button(
                label = retry,
                onClick = onRetry,
                modifier = if (fix != null) Modifier else Modifier.takesOffer(retry, onRetry),
                // Retrying can't help until the source has what it needs
                style = if (fix != null) ButtonStyle.Tonal else ButtonStyle.Filled,
            )
        }
    }
}
