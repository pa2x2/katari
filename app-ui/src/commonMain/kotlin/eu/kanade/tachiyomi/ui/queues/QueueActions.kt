package eu.kanade.tachiyomi.ui.queues

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Cancel
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.roundedfilled.Pause
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.button.FloatingActionButton
import app.katari.presentation.kit.navigation.AppBar
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What a queue's button does. */
enum class QueueMainAction { Pause, Resume, RetryAll }

@Composable
internal fun QueueMainButton(action: QueueMainAction, onClick: () -> Unit, modifier: Modifier) {
    FloatingActionButton(
        label = stringResource(
            when (action) {
                QueueMainAction.Pause -> MR.strings.action_pause
                QueueMainAction.Resume -> MR.strings.action_resume
                QueueMainAction.RetryAll -> MR.strings.action_retry_all
            },
        ),
        icon = when (action) {
            QueueMainAction.Pause -> MaterialSymbols.RoundedFilled.Pause
            QueueMainAction.Resume -> MaterialSymbols.RoundedFilled.PlayArrow
            QueueMainAction.RetryAll -> MaterialSymbols.Rounded.Refresh
        },
        onClick = onClick,
        modifier = modifier,
    )
}

/** A queue's menu; Retry failed is left out while the [mainAction] is the same. */
@Composable
internal fun queueMenu(
    hasFailed: Boolean,
    mainAction: QueueMainAction?,
    onRetryFailed: () -> Unit,
    onRemoveFailed: () -> Unit,
    onCancelAll: () -> Unit,
): List<AppBar.OverflowAction> = listOfNotNull(
    AppBar.OverflowAction(
        title = stringResource(MR.strings.action_retry_failed),
        onClick = onRetryFailed,
        icon = MaterialSymbols.Rounded.Refresh,
    ).takeIf { hasFailed && mainAction != QueueMainAction.RetryAll },
    AppBar.OverflowAction(
        title = stringResource(MR.strings.action_remove_failed),
        onClick = onRemoveFailed,
        icon = MaterialSymbols.Rounded.Close,
    ).takeIf { hasFailed },
    AppBar.OverflowAction(
        title = stringResource(MR.strings.action_cancel_all),
        onClick = onCancelAll,
        icon = MaterialSymbols.Rounded.Cancel,
    ),
)
