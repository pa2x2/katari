package eu.kanade.tachiyomi.ui.browse.source.preferences

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Edits a source's text preference. Unlike the app's own text settings it accepts an empty value, since sources
 * use one to mean "not set", such as a cleared custom domain. It closes once [enter] took the text; the failure it
 * returns otherwise is told under the field, which keeps what was typed.
 */
@Composable
internal fun SourceEditTextDialog(
    title: String,
    message: String?,
    editText: SourceEditText,
    onDismissRequest: () -> Unit,
    enter: (String) -> Exception?,
) {
    val state = rememberTextFieldState(editText.text)
    var failure by remember { mutableStateOf<Exception?>(null) }
    val focusRequester = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onDismissRequest,
        title = title,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_save),
            onClick = {
                failure = enter(state.text.toString())
                if (failure == null) onDismissRequest()
            },
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
            if (message != null) {
                Text(text = message, role = TextRole.Body, tone = ContentTone.Secondary)
            }
            SourceTextField(
                state = state,
                input = editText.input,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                hint = editText.hint,
                error = sourceFailureMessage(failure),
            )
        }
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}
