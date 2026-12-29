package app.katari.desktop.extension.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.DialogProperties
import app.katari.extension.compat.ExtensionDialogContent
import app.katari.extension.compat.ExtensionDialogState
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.dialog.DialogScrollEdges
import app.katari.presentation.kit.field.rememberSyncedTextFieldState
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourceEditTextInput
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourceTextField

/** An extension's [dialog] to read or fill in, such as a chapter's password or a sign-in. */
@Composable
internal fun ExtensionFormDialog(dialog: ExtensionDialogState, form: ExtensionDialogContent.Form) {
    val fields = form.parts.filterIsInstance<ExtensionDialogContent.Field>()
    val typed = fields.associate { field ->
        key(field.key) { field.key to rememberSyncedTextFieldState(field.text, field.onTextChange, field.textChanges) }
    }

    // What was typed last is told by the next frame, which a button pressed right after it would overtake
    fun ExtensionDialogContent.Button.action() = DialogAction(
        label = label,
        onClick = {
            fields.forEach { it.onTextChange(typed.getValue(it.key).text.toString()) }
            onClick()
        },
        enabled = isEnabled,
    )
    Dialog(
        onDismissRequest = dialog.onCloseRequest,
        title = dialog.title,
        confirm = form.confirm?.action(),
        dismiss = form.dismiss?.action() ?: dialog.cancelAction().takeIf { form.confirm == null },
        properties = DialogProperties(
            dismissOnBackPress = dialog.cancelable,
            dismissOnClickOutside = dialog.cancelable && dialog.canceledOnTouchOutside,
        ),
        content = if (form.parts.isEmpty()) null else ({ FormParts(form.parts, typed) }),
    )
}

@Composable
private fun FormParts(parts: List<ExtensionDialogContent.Part>, typed: Map<Any, TextFieldState>) {
    val fields = parts.filterIsInstance<ExtensionDialogContent.Field>()
    val start = fields.firstOrNull { it.isFocused && it.isEnabled } ?: fields.firstOrNull { it.isEnabled }
    val focusRequest = fields.maxOfOrNull { it.focusRequest }
    val focusRequester = remember { FocusRequester() }
    val scroll = rememberScrollState()
    DialogScrollEdges(scroll) {
        Column(
            modifier = Modifier.verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
        ) {
            parts.forEach { part ->
                when (part) {
                    is ExtensionDialogContent.Text -> Text(part.text)
                    is ExtensionDialogContent.Field -> key(part.key) {
                        SourceTextField(
                            state = typed.getValue(part.key),
                            input = remember(part.inputType, part.isSecret) {
                                SourceEditTextInput.of(part.inputType, part.isSecret)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (part == start) Modifier.focusRequester(focusRequester) else Modifier)
                                .onFocusChanged { if (it.hasFocus) part.onFocus(focusRequest ?: 0) },
                            // Nothing else names a field once its hint gave way to what is typed
                            label = part.hint,
                            enabled = part.isEnabled,
                            error = part.error,
                            singleLineImeAction = if (part == fields.last()) ImeAction.Unspecified else ImeAction.Next,
                        )
                    }
                }
            }
        }
    }
    // Also once the extension takes input again after it disabled every field, which left none focused
    LaunchedEffect(start != null, focusRequest) {
        if (start != null) focusRequester.requestFocus()
    }
}
