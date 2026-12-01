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
    val downloadList by viewModel.state.collectAsStateWithLifecycle()
    var sortExpanded by remember { mutableStateOf(false) }
    return TabContent(
        titleRes = MR.strings.label_downloads_tab,
        badgeNumber = downloadList.sumOf { it.items.size }.takeIf { it > 0 },
        actions = if (downloadList.isEmpty()) {
            emptyList()
        } else {
            listOf(
                AppBar.Action(
                    title = stringResource(MR.strings.action_sort),
                    icon = MaterialSymbols.AutoMirroredRounded.Sort,
                    onClick = { sortExpanded = true },
                ),
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.action_cancel_all),
                    onClick = viewModel::clearQueue,
                    icon = MaterialSymbols.Rounded.Cancel,
                ),
            )
        },
        content = { contentPadding, _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (downloadList.isEmpty()) {
                    EmptyScreen(
                        stringRes = MR.strings.information_no_downloads,
                        reason = EmptyReason.NothingRecent,
                        modifier = Modifier.padding(contentPadding),
                    )
                } else {
                    DownloadQueueList(downloadList, viewModel, contentPadding)
                }
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    SortMenu(viewModel, expanded = sortExpanded, onDismissRequest = { sortExpanded = false })
                }
                if (downloadList.isNotEmpty()) {
                    PauseButton(
                        viewModel = viewModel,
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
private fun PauseButton(viewModel: DownloadQueueViewModel, modifier: Modifier) {
    val isRunning by viewModel.isDownloaderRunning.collectAsStateWithLifecycle()
    FloatingActionButton(
        label = stringResource(if (isRunning) MR.strings.action_pause else MR.strings.action_resume),
        icon = if (isRunning) MaterialSymbols.RoundedFilled.Pause else MaterialSymbols.RoundedFilled.PlayArrow,
        onClick = { if (isRunning) viewModel.pauseDownloads() else viewModel.startDownloads() },
        modifier = modifier,
    )
}
