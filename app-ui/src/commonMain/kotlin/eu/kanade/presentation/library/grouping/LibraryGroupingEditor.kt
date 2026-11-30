package eu.kanade.presentation.library.grouping

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.LibraryMetrics
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.dragsWithMouse
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.library.model.LibraryGrouping
import tachiyomi.domain.library.model.LibraryGroupingDimension
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun LibraryGroupingEditor(
    grouping: LibraryGrouping,
    onGroupingChange: (LibraryGrouping) -> Unit,
    modifier: Modifier = Modifier,
) {
    val orderedDimensions = remember {
        (grouping.dimensions + LibraryGroupingDimension.entries)
            .distinct()
            .toMutableStateList()
    }
    val enabledDimensions = remember {
        grouping.dimensions.toMutableStateList()
    }

    LaunchedEffect(grouping) {
        val localGrouping = orderedDimensions.filter(enabledDimensions::contains)
        if (grouping.dimensions != localGrouping) {
            enabledDimensions.clear()
            enabledDimensions.addAll(grouping.dimensions)
            val reconciledOrder = grouping.dimensions + orderedDimensions.filterNot(grouping.dimensions::contains)
            orderedDimensions.clear()
            orderedDimensions.addAll(reconciledOrder)
        }
    }

    fun commitGrouping() {
        onGroupingChange(
            LibraryGrouping(orderedDimensions.filter(enabledDimensions::contains)),
        )
    }

    val listState = rememberLazyListState()
    fun move(from: Int, to: Int) {
        orderedDimensions.add(to, orderedDimensions.removeAt(from))
        commitGrouping()
    }
    val reorderableState = rememberReorderableLazyListState(listState, PaddingValues()) { from, to ->
        val fromIndex = orderedDimensions.indexOfFirst { it.name == from.key }
        val toIndex = orderedDimensions.indexOfFirst { it.name == to.key }
        if (fromIndex == -1 || toIndex == -1) return@rememberReorderableLazyListState
        move(fromIndex, toIndex)
    }

    Column(modifier = modifier) {
        RowGroupNote(stringResource(MR.strings.library_grouping_hierarchy_summary))
        RowList(
            modifier = Modifier.heightIn(max = LibraryMetrics.groupingEditorMaxHeight),
            state = listState,
        ) {
            itemsIndexed(
                items = orderedDimensions,
                key = { _, dimension -> dimension.name },
            ) { index, dimension ->
                ReorderableItem(reorderableState, dimension.name) { isDragging ->
                    RowGroupItem(
                        position = RowGroupPosition.of(index, orderedDimensions.size),
                        lifted = isDragging,
                    ) {
                        LibraryGroupingDimensionItem(
                            dimension = dimension,
                            position = ReorderPosition(index, orderedDimensions.size) { to -> move(index, to) },
                            checked = dimension in enabledDimensions,
                            roleLabel = groupingRoleLabel(
                                dimension = dimension,
                                orderedDimensions = orderedDimensions,
                                enabledDimensions = enabledDimensions,
                            ),
                            onCheckedChange = { checked ->
                                if (checked) {
                                    if (dimension !in enabledDimensions) enabledDimensions += dimension
                                } else {
                                    enabledDimensions -= dimension
                                }
                                commitGrouping()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun groupingRoleLabel(
    dimension: LibraryGroupingDimension,
    orderedDimensions: List<LibraryGroupingDimension>,
    enabledDimensions: List<LibraryGroupingDimension>,
): String? {
    val enabledInOrder = orderedDimensions.filter(enabledDimensions::contains)
    return when (enabledInOrder.indexOf(dimension)) {
        0 -> stringResource(MR.strings.library_grouping_primary_tabs)
        1 -> stringResource(MR.strings.library_grouping_secondary_tabs)
        2 -> stringResource(MR.strings.library_grouping_tertiary_tabs)
        else -> null
    }
}

@Composable
private fun ReorderableCollectionItemScope.LibraryGroupingDimensionItem(
    dimension: LibraryGroupingDimension,
    position: ReorderPosition,
    checked: Boolean,
    roleLabel: String?,
    onCheckedChange: (Boolean) -> Unit,
) {
    CheckRow(
        title = libraryGroupingDimensionLabel(dimension),
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.dragsWithMouse(this),
        subtitle = roleLabel,
        trailing = {
            ReorderHandle(Modifier.draggableHandle(), position = position)
        },
    )
}
