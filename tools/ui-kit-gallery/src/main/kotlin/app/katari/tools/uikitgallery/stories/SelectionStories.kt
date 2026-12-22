package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.DragPreview
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.ReorderMenuItems
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.ReorderableRowGroupItem
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.dragsWithMouse
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.OverflowMenu
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.selection.ItemAction
import app.katari.presentation.kit.selection.ItemSelection
import app.katari.presentation.kit.selection.SelectableItems
import app.katari.presentation.kit.selection.SelectionActions
import app.katari.presentation.kit.selection.selectableItem
import app.katari.tools.uikitgallery.story.window
import sh.calvin.reorderable.rememberReorderableLazyListState

internal val SelectionStories = listOf(
    window("selectable-items", "Picking several items", "SelectableItems", "Modifier.selectableItem") {
        val selected = remember { mutableStateListOf(1, 2) }
        SelectableItems(
            ItemSelection(selected.isNotEmpty(), onSelectAll = {}, onClear = selected::clear),
            SelectionActions(listOf(ItemAction("Download", MaterialSymbols.Rounded.Download))),
        ) {
            Scaffold(topBar = { AppBar("${selected.size} selected", navigateUp = {}) }) { padding ->
                RowList(contentPadding = padding) {
                    items(ROWS) { index ->
                        val toggle = { if (!selected.remove(index)) selected += index }
                        RowGroupItem(RowGroupPosition.of(index, ROWS), selected = index in selected) {
                            SettingsRow(
                                "Chapter ${ROWS - index}",
                                modifier = Modifier.selectableItem(index in selected, toggle, toggle, onOpen = {}),
                                subtitle = "Hold, or right-click, to pick it",
                            )
                        }
                    }
                }
            }
        }
    },
    window("reorderable-rows", "Rows to put in order", "ReorderableRowGroupItem", "ReorderMenuItems", "DragPreview") {
        val names = remember { mutableStateListOf("Reading", "Favourites", "Finished", "Later") }
        val list = rememberLazyListState()
        val reorder = rememberReorderableLazyListState(list) { from, to ->
            names.add(to.index, names.removeAt(from.index))
        }
        Scaffold(topBar = { AppBar("Categories", navigateUp = {}) }) { padding ->
            RowList(state = list, contentPadding = padding) {
                itemsIndexed(names, key = { _, name -> name }) { index, name ->
                    val position = ReorderPosition(index, names.size) { to -> names.add(to, names.removeAt(index)) }
                    ReorderableRowGroupItem(reorder, name, RowGroupPosition.of(index, names.size)) {
                        SettingsRow(
                            name,
                            modifier = Modifier.dragsWithMouse(this),
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OverflowMenu { ReorderMenuItems(position) }
                                    ReorderHandle(Modifier.draggableHandle(), position = position)
                                }
                            },
                        )
                    }
                }
            }
            Box(Modifier.fillMaxSize()) {
                DropdownMenu(true, {}) { ReorderMenuItems(ReorderPosition(1, names.size) {}) }
                DragPreview(DROP_AT, valid = true) { Text("Can be dropped here") }
                DragPreview(REFUSED_AT, valid = false) { Text("Can't be dropped here") }
            }
        }
    },
)

private const val ROWS = 8
private val DROP_AT = Offset(300f, 1000f)
private val REFUSED_AT = Offset(300f, 1200f)
