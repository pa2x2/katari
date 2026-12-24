package app.katari.entry.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.Checkbox
import app.katari.presentation.kit.control.TriStateCheckbox
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.SettingsRow
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Which categories entries are in, or go in as they join the library. [onEditCategories] opens the category editor and
 * gets what was picked so far, for a screen that brings the dialog back afterwards; null where the editor can't be
 * reached, such as from a viewer. The list opens at [added], the category made there.
 */
@Composable
fun ChangeCategoryDialog(
    initialSelection: List<CheckboxState<Category>>,
    onDismissRequest: () -> Unit,
    onEditCategories: ((List<CheckboxState<Category>>) -> Unit)?,
    onConfirm: (List<Long>, List<Long>) -> Unit,
    added: Category? = null,
) {
    if (initialSelection.isEmpty()) {
        Dialog(
            onDismissRequest = onDismissRequest,
            title = stringResource(MR.strings.action_move_category),
            confirm = onEditCategories?.let { edit ->
                DialogAction(
                    label = stringResource(MR.strings.action_edit_categories),
                    onClick = {
                        onDismissRequest()
                        edit(initialSelection)
                    },
                )
            },
        ) {
            Text(text = stringResource(MR.strings.information_empty_category_dialog))
        }
        return
    }
    var selection by remember { mutableStateOf(initialSelection) }
    val names = selection.map { it.value.visualName }
    ChoiceDialog(
        title = stringResource(MR.strings.action_move_category),
        options = selection.indices.toList(),
        optionLabel = { names[it] },
        onDismissRequest = onDismissRequest,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_save),
            onClick = {
                onDismissRequest()
                onConfirm(
                    selection
                        .filter { it is CheckboxState.State.Checked || it is CheckboxState.TriState.Include }
                        .map { it.value.id },
                    selection
                        .filter { it is CheckboxState.State.None || it is CheckboxState.TriState.None }
                        .map { it.value.id },
                )
            },
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        startAt = added?.let { category -> selection.indexOfFirst { it.value.id == category.id } },
        neutral = onEditCategories?.let { edit ->
            DialogAction(
                label = stringResource(MR.strings.action_edit),
                onClick = {
                    onDismissRequest()
                    edit(selection)
                },
            )
        },
    ) { index ->
        val checkbox = selection[index]
        SettingsRow(
            title = names[index],
            leading = {
                when (checkbox) {
                    is CheckboxState.TriState -> TriStateCheckbox(
                        state = checkbox.asToggleableState(),
                        onClick = null,
                    )
                    is CheckboxState.State -> Checkbox(checked = checkbox.isChecked, onCheckedChange = null)
                }
            },
            role = Role.Checkbox,
            onClick = { selection = selection.toMutableList().apply { this[index] = checkbox.next() } },
        )
    }
}

private fun <T> CheckboxState.TriState<T>.asToggleableState() = when (this) {
    is CheckboxState.TriState.Exclude -> ToggleableState.Indeterminate
    is CheckboxState.TriState.Include -> ToggleableState.On
    is CheckboxState.TriState.None -> ToggleableState.Off
}
