package eu.kanade.tachiyomi.ui.download

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Sort
import app.katari.icons.materialsymbols.rounded.ArrowDownward
import app.katari.icons.materialsymbols.rounded.ArrowUpward
import app.katari.icons.materialsymbols.rounded.Cancel
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.roundedfilled.Pause
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.button.FloatingActionButton
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.menu.NestedMenuItem
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.components.TabContent
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The download queue as a tab of the queue screen, with its sorting, Cancel all and Pause. */
@Composable
internal fun downloadQueueDownloadsTab(viewModel: DownloadQueueViewModel): TabContent {
    val queue by viewModel.state.collectAsStateWithLifecycle()
    var sortExpanded by remember { mutableStateOf(false) }
    return TabContent(
        titleRes = MR.strings.downloads,
        badgeNumber = queue.count.takeIf { it > 0 },
        actions = if (queue.groups.isEmpty()) {
            emptyList()
        } else {
            listOf(
                AppBar.Action(
                    title = stringResource(MR.strings.action_sort),
                    icon = MaterialSymbols.AutoMirroredRounded.Sort,
                    onClick = { sortExpanded = true },
                ),
            ) + queueActions(queue, viewModel)
        },
        content = { contentPadding, _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (queue.count == 0) {
                    EmptyScreen(
                        stringRes = MR.strings.information_no_downloads,
                        reason = EmptyReason.NothingRecent,
                        modifier = Modifier.padding(contentPadding),
                    )
                } else {
                    DownloadQueueList(queue, viewModel, contentPadding)
                }
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    SortMenu(viewModel, expanded = sortExpanded, onDismissRequest = { sortExpanded = false })
                }
                queue.mainAction?.let { action ->
                    MainButton(
                        action = action,
                        onClick = { viewModel.run(action) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(contentPadding)
                            .padding(KatariTheme.spacing.l),
                    )
                }
            }
        },
    )
}

@Composable
private fun queueActions(queue: DownloadQueueState, viewModel: DownloadQueueViewModel): List<AppBar.OverflowAction> {
    val hasFailed = queue.failed.isNotEmpty()
    return listOfNotNull(
        AppBar.OverflowAction(
            title = stringResource(MR.strings.action_retry_failed),
            onClick = viewModel::retryFailed,
            icon = MaterialSymbols.Rounded.Refresh,
        ).takeIf { hasFailed && queue.mainAction != DownloadQueueMainAction.RetryAll },
        AppBar.OverflowAction(
            title = stringResource(MR.strings.action_remove_failed),
            onClick = viewModel::removeFailed,
            icon = MaterialSymbols.Rounded.Close,
        ).takeIf { hasFailed },
        AppBar.OverflowAction(
            title = stringResource(MR.strings.action_cancel_all),
            onClick = viewModel::cancelAll,
            icon = MaterialSymbols.Rounded.Cancel,
        ),
    )
}

@Composable
private fun SortMenu(
    viewModel: DownloadQueueViewModel,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest) {
        NestedMenuItem(
            label = stringResource(MR.strings.action_order_by_upload_date),
            children = { closeMenu ->
                DropdownMenuItem(
                    label = stringResource(MR.strings.action_newest),
                    onClick = {
                        viewModel.sort({ it.dateUpload }, reverse = true)
                        closeMenu()
                    },
                    icon = MaterialSymbols.Rounded.ArrowDownward,
                )
                DropdownMenuItem(
                    label = stringResource(MR.strings.action_oldest),
                    onClick = {
                        viewModel.sort({ it.dateUpload }, reverse = false)
                        closeMenu()
                    },
                    icon = MaterialSymbols.Rounded.ArrowUpward,
                )
            },
        )
        NestedMenuItem(
            label = stringResource(MR.strings.action_order_by_item_number),
            children = { closeMenu ->
                DropdownMenuItem(
                    label = stringResource(MR.strings.action_asc),
                    onClick = {
                        viewModel.sort({ it.chapterNumber }, reverse = false)
                        closeMenu()
                    },
                    icon = MaterialSymbols.Rounded.ArrowUpward,
                )
                DropdownMenuItem(
                    label = stringResource(MR.strings.action_desc),
                    onClick = {
                        viewModel.sort({ it.chapterNumber }, reverse = true)
                        closeMenu()
                    },
                    icon = MaterialSymbols.Rounded.ArrowDownward,
                )
            },
        )
    }
}

@Composable
private fun MainButton(action: DownloadQueueMainAction, onClick: () -> Unit, modifier: Modifier) {
    FloatingActionButton(
        label = stringResource(
            when (action) {
                DownloadQueueMainAction.Pause -> MR.strings.action_pause
                DownloadQueueMainAction.Resume -> MR.strings.action_resume
                DownloadQueueMainAction.RetryAll -> MR.strings.action_retry_all
            },
        ),
        icon = when (action) {
            DownloadQueueMainAction.Pause -> MaterialSymbols.RoundedFilled.Pause
            DownloadQueueMainAction.Resume -> MaterialSymbols.RoundedFilled.PlayArrow
            DownloadQueueMainAction.RetryAll -> MaterialSymbols.Rounded.Refresh
        },
        onClick = onClick,
        modifier = modifier,
    )
}
