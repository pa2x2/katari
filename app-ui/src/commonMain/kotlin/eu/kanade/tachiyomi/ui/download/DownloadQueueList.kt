package eu.kanade.tachiyomi.ui.download

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Lock
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.ReorderableRowGroupItem
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.surface.AvatarSize
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.profiles.ui.components.ProfileAvatar
import eu.kanade.tachiyomi.ui.queues.summary
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import sh.calvin.reorderable.rememberScroller
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The queue as one card per source, with what it waits for above them and how much other profiles have queued below. A
 * download is dragged within its source's card; dragging a source's header folds the cards away so whole sources can be
 * reordered, as the queue is fetched in this order.
 */
@Composable
internal fun DownloadQueueList(
    state: DownloadQueueState,
    viewModel: DownloadQueueViewModel,
    contentPadding: PaddingValues,
) {
    val queue = state.groups
    val held = state.hold?.let { stringResource(it.waitingFor.label) }
    // What the current drag may swap with: the key of the dragged download's source, or SOURCES_DRAG.
    var dragScope by remember { mutableStateOf<String?>(null) }
    // The release animation starts from the finger, so the last dragged row stays held while it settles too
    var lastDraggedKey by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val listCoordinates = remember { ListCoordinatesHolder() }
    val draggingGroup by rememberUpdatedState(queue.find { it.key == dragScope })
    // Auto-scroll would otherwise carry a download held at its card's edge off screen
    val groupScrollState = remember(listState) {
        LimitedScrollableState(listState) { pixels ->
            draggingGroup?.let { listState.limitScrollToGroup(it, pixels) } ?: pixels
        }
    }
    val reorderableState = rememberReorderableLazyListState(
        lazyListState = listState,
        scrollThresholdPadding = contentPadding,
        scroller = rememberScroller(
            scrollableState = groupScrollState,
            pixelAmountProvider = { listState.layoutInfo.viewportSize.height * AUTO_SCROLL_STEP },
        ),
    ) { from, to ->
        viewModel.arrange(from.key as String, to.key as String)
    }
    val onDragStopped = {
        dragScope = null
        viewModel.submitArrangement()
    }
    val canMoveSources = queue.size > 1

    RowList(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { listCoordinates.value = it },
        state = listState,
        // Room for the Pause button over the end of the list.
        contentPadding = contentPadding + PaddingValues(
            top = KatariTheme.spacing.s,
            bottom = KatariTheme.sizes.touchTarget + KatariTheme.spacing.xxl,
        ),
    ) {
        state.hold?.takeIf { it.holdsAll }?.let { hold ->
            item(key = "notice", contentType = "notice") {
                DownloadQueueNotice(
                    waitingFor = hold.waitingFor,
                    onAllowAnyNetwork = viewModel::allowAnyNetwork,
                    modifier = itemMotion(),
                )
            }
        }
        queue.forEach { group ->
            item(key = group.key, contentType = "source") {
                ReorderableItem(
                    state = reorderableState,
                    key = group.key,
                    enabled = canMoveSources && (dragScope == null || dragScope == SOURCES_DRAG),
                ) {
                    RowGroupHeader(
                        text = group.sourceName,
                        modifier = itemMotion(),
                        actions = {
                            Text(
                                text = group.items.size.toString(),
                                role = TextRole.Label,
                                tone = ContentTone.Secondary,
                            )
                            if (canMoveSources) {
                                ReorderHandle(
                                    Modifier.draggableHandle(
                                        onDragStarted = { dragScope = SOURCES_DRAG },
                                        onDragStopped = onDragStopped,
                                    ),
                                )
                            }
                        },
                    )
                }
            }
            if (dragScope == SOURCES_DRAG) return@forEach
            group.items.forEachIndexed { index, download ->
                item(key = download.key, contentType = "download") {
                    ReorderableRowGroupItem(
                        state = reorderableState,
                        key = download.key,
                        position = RowGroupPosition.of(index, group.items.size),
                        reorder = ReorderPosition(index, group.items.size) { to ->
                            viewModel.arrange(download.key, group.items[to].key)
                            viewModel.submitArrangement()
                        },
                        enabled = dragScope == null || dragScope == group.key,
                        modifier = if (download.key == lastDraggedKey) {
                            Modifier.keepInGroup(
                                lazyListState = listState,
                                listCoordinates = listCoordinates,
                                groupKey = group.key,
                                lastItemKey = group.items.last().key,
                            )
                        } else {
                            Modifier
                        },
                    ) {
                        DownloadQueueRow(
                            item = download,
                            held = held.takeUnless { state.hold?.exempt?.contains(download.identity) == true },
                            isFirstInGroup = index == 0,
                            isLastInGroup = index == group.items.lastIndex,
                            handleModifier = Modifier.draggableHandle(
                                onDragStarted = {
                                    dragScope = group.key
                                    lastDraggedKey = download.key
                                },
                                onDragStopped = onDragStopped,
                            ),
                            onMove = { toTop -> viewModel.moveItem(download, toTop) },
                            onMoveSeries = { toTop -> viewModel.moveSeries(download, toTop) },
                            failureMessages = viewModel.failureMessages,
                            onRetry = { viewModel.retry(download) },
                            onCancel = { viewModel.cancel(download) },
                            onCancelSeries = { viewModel.cancelSeries(download) },
                        )
                    }
                }
            }
        }
        if (state.others.isNotEmpty()) otherProfiles(state.others)
    }
}

private fun LazyListScope.otherProfiles(others: List<OtherProfileDownloads>) {
    item(key = "others", contentType = "header") {
        RowGroupHeader(stringResource(MR.strings.queues_other_profiles), modifier = itemMotion())
    }
    rowGroupItems(others, key = { "profile:${it.profile.id}" }, contentType = { "profile" }) { other ->
        if (other.isLocked) {
            val count = other.queue.pending + other.queue.failed
            SettingsRow(
                title = other.profile.name,
                subtitle = listOf(
                    stringResource(MR.strings.profiles_locked),
                    pluralStringResource(MR.plurals.download_count, count, count),
                ).joinToLine(),
                icon = MaterialSymbols.Rounded.Lock,
            )
        } else {
            SettingsRow(
                title = other.profile.name,
                subtitle = other.queue.summary(),
                leading = { ProfileAvatar(colorSeed = other.profile.colorSeed, size = AvatarSize.Row) },
            )
        }
    }
}

private const val SOURCES_DRAG = "sources"

// Share of the list's height auto-scroll moves per step while a row is held at its edge
private const val AUTO_SCROLL_STEP = 0.05f
