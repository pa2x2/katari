package eu.kanade.tachiyomi.ui.download

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.download.EntryDownloadPhase
import app.katari.entry.interactions.download.EntryDownloadQueueItem
import app.katari.entry.interactions.download.description
import app.katari.entry.interactions.download.resolve
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Cancel
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.MoreVert
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.rounded.VerticalAlignBottom
import app.katari.icons.materialsymbols.rounded.VerticalAlignTop
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.progress.LinearProgressIndicator
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * One queued download: the series, then its chapter and state, with a bar while it transfers. One not started yet says
 * [held] while the queue waits for something. [handleModifier] makes
 * the leading handle drag the row within its source group, which [position] moves it in without dragging.
 */
@Composable
internal fun DownloadQueueRow(
    item: EntryDownloadQueueItem,
    held: String?,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    handleModifier: Modifier,
    position: ReorderPosition,
    failureMessages: DownloadFailureMessages,
    onRetry: () -> Unit,
    onMove: (moveToTop: Boolean) -> Unit,
    onMoveSeries: (moveToTop: Boolean) -> Unit,
    onCancel: () -> Unit,
    onCancelSeries: () -> Unit,
) {
    val context = currentPlatformContext()
    val presentation = item.presentation
    val failed = presentation.phase == EntryDownloadPhase.FAILED
    val status = remember(presentation, held, context) {
        held?.takeIf { presentation.phase == EntryDownloadPhase.QUEUED }?.let { return@remember it }
        presentation.failure?.let { failureMessages.message(context, it) }
            ?: presentation.description()?.resolve(context)
    }
    SettingsRow(
        title = item.title,
        leading = {
            ReorderHandle(handleModifier, position = position)
        },
        trailing = {
            RowMenu(
                // A title that is always one chapter has no other downloads for the series' actions to reach
                hasSeriesActions = item.subtitle != null,
                isFirstInGroup = isFirstInGroup,
                isLastInGroup = isLastInGroup,
                onRetry = onRetry.takeIf { failed },
                onMove = onMove,
                onMoveSeries = onMoveSeries,
                onCancel = onCancel,
                onCancelSeries = onCancelSeries,
            )
        },
        below = {
            Text(
                text = listOfNotNull(item.subtitle, status).joinToString(" · "),
                role = TextRole.Supporting,
                tone = if (failed) ContentTone.Error else ContentTone.Inherit,
                maxLines = if (failed) FAILURE_MAX_LINES else 2,
                overflow = TextOverflow.Ellipsis,
            )
            when (presentation.phase) {
                EntryDownloadPhase.TRANSFERRING -> LinearProgressIndicator(
                    modifier = Modifier.padding(top = KatariTheme.spacing.s),
                    progress = { item.progress.toFloat() / item.progressMax },
                )
                EntryDownloadPhase.RESOLVING, EntryDownloadPhase.FINALIZING -> LinearProgressIndicator(
                    modifier = Modifier.padding(top = KatariTheme.spacing.s),
                )
                else -> Unit
            }
        },
    )
}

@Composable
private fun RowMenu(
    hasSeriesActions: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    /** Null unless the download failed. */
    onRetry: (() -> Unit)?,
    onMove: (moveToTop: Boolean) -> Unit,
    onMoveSeries: (moveToTop: Boolean) -> Unit,
    onCancel: () -> Unit,
    onCancelSeries: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            icon = MaterialSymbols.Rounded.MoreVert,
            contentDescription = stringResource(MR.strings.action_menu_overflow_description),
            onClick = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val entries = listOfNotNull(
                onRetry?.let { QueueRowAction(MR.strings.action_retry, MaterialSymbols.Rounded.Refresh, it) },
                QueueRowAction(MR.strings.action_move_to_top, MaterialSymbols.Rounded.VerticalAlignTop) {
                    onMove(true)
                }.takeUnless { isFirstInGroup },
                QueueRowAction(MR.strings.action_move_to_top_all_for_series, MaterialSymbols.Rounded.VerticalAlignTop) {
                    onMoveSeries(true)
                }.takeIf { hasSeriesActions },
                QueueRowAction(MR.strings.action_move_to_bottom, MaterialSymbols.Rounded.VerticalAlignBottom) {
                    onMove(false)
                }.takeUnless { isLastInGroup },
                QueueRowAction(
                    MR.strings.action_move_to_bottom_all_for_series,
                    MaterialSymbols.Rounded.VerticalAlignBottom,
                ) { onMoveSeries(false) }.takeIf { hasSeriesActions },
                QueueRowAction(MR.strings.action_cancel, MaterialSymbols.Rounded.Close, onCancel),
                QueueRowAction(MR.strings.cancel_all_for_series, MaterialSymbols.Rounded.Cancel, onCancelSeries)
                    .takeIf { hasSeriesActions },
            )
            entries.forEachIndexed { index, entry ->
                // Moving and cancelling are split into their own groups.
                if (index > 0 && entry.label == MR.strings.action_cancel) DropdownMenuDivider()
                DropdownMenuItem(label = stringResource(entry.label), onClick = entry.action, icon = entry.icon)
            }
        }
    }
}

// Room for a source's own words, which can be a whole page of text
private const val FAILURE_MAX_LINES = 6

private class QueueRowAction(val label: StringResource, val icon: ImageVector, val action: () -> Unit)
