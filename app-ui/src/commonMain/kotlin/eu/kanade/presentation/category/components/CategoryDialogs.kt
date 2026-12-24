package eu.kanade.presentation.category.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.field.TextField
import app.katari.presentation.kit.list.ToggleRow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun CategoryCreateDialog(
    onDismissRequest: () -> Unit,
    onCreate: (String) -> Unit,
    categories: List<String>,
) {
    var name by remember { mutableStateOf("") }

    val focusRequester = remember { FocusRequester() }
    val nameAlreadyExists = remember(name) { categories.contains(name) }

    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.action_add_category),
        confirm = DialogAction(
            label = stringResource(MR.strings.action_add),
            onClick = {
                onCreate(name)
                onDismissRequest()
            },
            enabled = name.isNotEmpty() && !nameAlreadyExists,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        TextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.focusRequester(focusRequester),
            label = stringResource(MR.strings.name),
            supportingText = if (name.isNotEmpty() && nameAlreadyExists) {
                stringResource(MR.strings.error_category_exists)
            } else {
                null
            },
            isError = name.isNotEmpty() && nameAlreadyExists,
        )
    }

    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
    }
}

/** Renames a category and switches whether library updates check it, applying both on confirm. */
@Composable
fun CategoryEditDialog(
    onDismissRequest: () -> Unit,
    onConfirm: (name: String, autoUpdate: Boolean) -> Unit,
    categories: List<String>,
    category: String,
    autoUpdate: Boolean,
) {
    var name by remember { mutableStateOf(category) }
    var checked by remember { mutableStateOf(autoUpdate) }
    val nameHasChanged = name != category

    val focusRequester = remember { FocusRequester() }
    val nameAlreadyExists = remember(name) { categories.contains(name) }

    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.action_edit_category),
        confirm = DialogAction(
            label = stringResource(MR.strings.action_save),
            onClick = {
                onConfirm(name, checked)
                onDismissRequest()
            },
            enabled = (nameHasChanged || checked != autoUpdate) &&
                name.isNotEmpty() &&
                !(nameHasChanged && nameAlreadyExists),
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Column {
            TextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.focusRequester(focusRequester),
                label = stringResource(MR.strings.name),
                supportingText = if (nameHasChanged && nameAlreadyExists) {
                    stringResource(MR.strings.error_category_exists)
                } else {
                    null
                },
                isError = nameHasChanged && nameAlreadyExists,
            )
            ToggleRow(
                title = stringResource(MR.strings.library_updates_check_automatically),
                checked = checked,
                onCheckedChange = { checked = it },
                subtitle = if (checked) null else stringResource(MR.strings.library_updates_category_off_summary),
            )
        }
    }

    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
    }
}

/** Asks before a category is deleted, saying what happens to its [titles] titles, [movingToDefault] of them in no other. */
@Composable
fun CategoryDeleteDialog(
    onDismissRequest: () -> Unit,
    onDelete: () -> Unit,
    category: String,
    titles: Int,
    movingToDefault: Int,
) {
    ConfirmDialog(
        title = stringResource(MR.strings.delete_named_title, category),
        text = when {
            titles == 0 -> null
            movingToDefault == titles ->
                pluralStringResource(MR.plurals.delete_category_titles_move_to_default, titles, titles)
            else -> listOfNotNull(
                pluralStringResource(MR.plurals.delete_category_titles_stay, titles, titles),
                movingToDefault.takeIf { it > 0 }?.let {
                    pluralStringResource(MR.plurals.delete_category_some_move_to_default, it, it)
                },
            ).joinToString(" ")
        },
        confirmLabel = stringResource(MR.strings.action_delete),
        onConfirm = {
            onDelete()
            onDismissRequest()
        },
        onDismissRequest = onDismissRequest,
        destructive = true,
        icon = MaterialSymbols.Rounded.Delete,
    )
}
