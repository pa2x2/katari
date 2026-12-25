package eu.kanade.tachiyomi.ui.browse.source.preferences

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
 * use one to mean "not set", such as a cleared custom domain.
 */
@Composable
internal fun SourceEditTextDialog(
    title: String,
    message: String?,
    input: SourceEditTextInput,
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val state = rememberTextFieldState(input.text)
    val focusRequester = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onDismissRequest,
        title = title,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_save),
            onClick = { onConfirm(state.text.toString()) },
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
            if (message != null) {
                Text(text = message, role = TextRole.Body, tone = ContentTone.Secondary)
            }
            SourceTextField(
                state = state,
                input = input,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        }
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}
