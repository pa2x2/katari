package eu.kanade.tachiyomi.ui.queues.chapterwork

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Cancel
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.MoreVert
import app.katari.icons.materialsymbols.rounded.PlayArrow
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.roundedfilled.Pause
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.button.FloatingActionButton
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.progress.LinearProgressIndicator
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.entry.chapterwork.ChapterWorkAction
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.helpLabel
import eu.kanade.tachiyomi.ui.entry.chapterwork.statusText
import tachiyomi.domain.entry.model.nameOf
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** One kind's chapter work queue as a tab of the queue screen, with its own Pause and Cancel all. */
@Composable
internal fun chapterWorkQueueTab(model: ChapterWorkQueueViewModel.Tab): TabContent {
    val rows by model.rows.collectAsStateWithLifecycle()
    val waiting by model.waiting.collectAsStateWithLifecycle()
    val paused by model.paused.collectAsStateWithLifecycle()
    val presentation = model.presentation
    val queue = rows.orEmpty()
    val failed = queue.filter { it.status is EntryChapterWorkStatus.Failed }
    return TabContent(
        titleRes = presentation.queueTitle,
        badgeNumber = queue.size.takeIf { it > 0 },
        actions = if (queue.isEmpty()) {
            emptyList()
        } else {
            listOfNotNull(
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.action_retry_all_failed),
                    onClick = { model.retry(failed) },
                    icon = MaterialSymbols.Rounded.Refresh,
                ).takeIf { failed.isNotEmpty() },
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.action_cancel_all),
                    onClick = model::cancelAll,
                    icon = MaterialSymbols.Rounded.Cancel,
                ),
            )
        },
        content = { contentPadding, _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (rows != null && queue.isEmpty()) {
                    EmptyScreen(
                        stringRes = presentation.emptyQueue,
                        reason = EmptyReason.NothingRecent,
                        modifier = Modifier.padding(contentPadding),
                    )
                } else {
                    RowList(
                        // Room for the Pause button over the end of the list.
                        contentPadding = PaddingValues(
                            top = contentPadding.calculateTopPadding() + KatariTheme.spacing.s,
                            bottom = contentPadding.calculateBottomPadding() +
                                KatariTheme.sizes.touchTarget +
                                KatariTheme.spacing.xxl,
                        ),
                    ) {
                        rowGroupItems(queue, key = { it.chapter.id }) { row ->
                            QueueRow(
                                row = row,
                                presentation = presentation,
                                held = when {
                                    paused -> stringResource(presentation.pausedStatus)
                                    else -> waiting?.let { stringResource(presentation.waitingLabel(it)) }
                                },
                                onStartNow = { model.startNow(row) },
                                onRetry = { model.retry(listOf(row)) },
                                onCancel = { model.cancel(row) },
                            )
                        }
                    }
                }
                if (queue.isNotEmpty()) {
                    FloatingActionButton(
                        label = stringResource(if (paused) MR.strings.action_resume else MR.strings.action_pause),
                        icon = if (paused) {
                            MaterialSymbols.RoundedFilled.PlayArrow
                        } else {
                            MaterialSymbols.RoundedFilled.Pause
                        },
                        onClick = { if (paused) model.resume() else model.pause() },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(contentPadding)
                            .padding(KatariTheme.spacing.l),
                    )
                }
            }
            model.queueing.Overlay()
        },
    )
}

/**
 * One queued chapter. A queued chapter shows [held] instead of its status while the queue is paused or waits for a
 * charger or a network.
 */
@Composable
private fun QueueRow(
    row: ChapterWorkQueueRow,
    presentation: ChapterWorkPresentation,
    held: String?,
    onStartNow: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
) {
    val status = row.status
    val statusText = held.takeIf { status == EntryChapterWorkStatus.Queued } ?: presentation.statusText(status)
    SettingsRow(
        title = row.entry.title,
        trailing = {
            RowActions(
                status = status,
                cancelLabel = stringResource(presentation.actionLabel(ChapterWorkAction.CANCEL)),
                onStartNow = onStartNow,
                onRetry = onRetry,
                onCancel = onCancel,
            )
        },
        below = {
            Text(
                text = listOfNotNull(row.entry.nameOf(row.chapter), statusText).joinToString(" · "),
                role = TextRole.Supporting,
                tone = if (status is EntryChapterWorkStatus.Failed) ContentTone.Error else ContentTone.Inherit,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (status is EntryChapterWorkStatus.Working) {
                val progress = status.progress
                LinearProgressIndicator(
                    modifier = Modifier.padding(top = KatariTheme.spacing.s),
                    progress = if (progress.total > 0) {
                        { progress.done.toFloat() / progress.total }
                    } else {
                        null
                    },
                )
            }
        },
    )
}

@Composable
private fun RowActions(
    status: EntryChapterWorkStatus,
    cancelLabel: String,
    onStartNow: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (status is EntryChapterWorkStatus.Failed) {
            Button(
                label = stringResource(status.failure.helpLabel),
                onClick = onRetry,
                style = ButtonStyle.Text,
            )
        }
        Box {
            IconButton(
                icon = MaterialSymbols.Rounded.MoreVert,
                contentDescription = stringResource(MR.strings.action_menu_overflow_description),
                onClick = { expanded = true },
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                if (status == EntryChapterWorkStatus.Queued) {
                    DropdownMenuItem(
                        label = stringResource(MR.strings.action_start_now),
                        onClick = {
                            expanded = false
                            onStartNow()
                        },
                        icon = MaterialSymbols.Rounded.PlayArrow,
                    )
                }
                DropdownMenuItem(
                    label = cancelLabel,
                    onClick = {
                        expanded = false
                        onCancel()
                    },
                    icon = MaterialSymbols.Rounded.Close,
                )
            }
        }
    }
}
