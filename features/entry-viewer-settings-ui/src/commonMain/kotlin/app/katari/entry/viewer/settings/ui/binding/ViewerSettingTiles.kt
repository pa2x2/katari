package app.katari.entry.viewer.settings.ui.binding

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.updateEntry
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.presentation.kit.control.PictureChoiceTile
import app.katari.presentation.kit.list.ChoiceTileGrid
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenuItem
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * [values] of [binding] as pictures in a viewer's settings, such as tap-zone layouts or reading modes, where a pick is
 * the open entry's own value, tagged as its chip would be ([choiceTag]). [onSelect] makes the
 * pick where more than the setting follows it, such as the comic reader rebuilding its viewer for a reading mode.
 * [onEdit] gives what edits a value the person made, such as saved colours, or null for one they can't edit; holding the
 * value or its right-click menu opens it.
 * [applies] says whether a value applies right now; one that doesn't is dimmed but can still be picked.
 */
@Composable
fun <T> ViewerSettingTiles(
    title: String,
    binding: ViewerSettingBinding<T>,
    values: List<T>,
    label: @Composable (T) -> String,
    onSelect: suspend (T) -> Unit = { binding.updateEntry(it) },
    onEdit: (T) -> (() -> Unit)? = { null },
    applies: (T) -> Boolean = { true },
    picture: @Composable (T) -> Unit,
) {
    val state by binding.state.collectAsState()
    val scope = rememberCoroutineScope()
    Column {
        RowGroupHeader(title, setting = binding.definition.profilePreference)
        ChoiceTileGrid(values) { value ->
            val edit = onEdit(value)
            ContextMenuBox(menu = { close ->
                EditMenuItem(close, onEdit = { edit?.invoke() })
            }, enabled = edit != null) {
                PictureChoiceTile(
                    label = label(value),
                    selected = state.effectiveValue == value,
                    onClick = { scope.launch { onSelect(value) } },
                    tag = state.choiceTag(value),
                    onLongClick = edit,
                    applies = applies(value),
                    picture = { picture(value) },
                )
            }
        }
    }
}

@Composable
private fun EditMenuItem(close: () -> Unit, onEdit: () -> Unit) {
    DropdownMenuItem(
        label = stringResource(MR.strings.action_edit),
        onClick = {
            close()
            onEdit()
        },
        icon = MaterialSymbols.Rounded.Edit,
    )
}
