package eu.kanade.tachiyomi.ui.browse.source.preferences

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import app.katari.core.platform.currentPlatformContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Visibility
import app.katari.icons.materialsymbols.rounded.VisibilityOff
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.field.SecureTextField
import app.katari.presentation.kit.field.TextField
import app.katari.ui.di.LocalAppUiGraph
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A field a source asks for text with, such as a text preference's, typed into the way the source set it up ([input]).
 * [label] names it where nothing around it does, such as a dialog's title. [hint] is the source's own while the field is
 * empty. [error] says what is wrong with the text.
 * [onDone] and [singleLineImeAction] are for a field outside a dialog, whose confirm action a single line's Done key
 * runs otherwise.
 */
@Composable
fun SourceTextField(
    state: TextFieldState,
    input: SourceEditTextInput,
    modifier: Modifier = Modifier,
    label: String? = null,
    hint: String? = null,
    enabled: Boolean = true,
    error: String? = null,
    singleLineImeAction: ImeAction = ImeAction.Unspecified,
    onDone: (() -> Unit)? = null,
) {
    val keyboardOptions = remember(input, singleLineImeAction) { input.keyboardOptions(singleLineImeAction) }
    if (input.secret) {
        var revealed by remember { mutableStateOf(false) }
        SecureTextField(
            state = state,
            modifier = modifier,
            label = label ?: hint,
            supportingText = error,
            isError = error != null,
            enabled = enabled,
            revealed = revealed,
            trailingIcon = {
                IconButton(
                    icon = if (revealed) MaterialSymbols.Rounded.VisibilityOff else MaterialSymbols.Rounded.Visibility,
                    contentDescription = stringResource(
                        if (revealed) MR.strings.action_hide_password else MR.strings.action_show_password,
                    ),
                    onClick = { revealed = !revealed },
                )
            },
            keyboardOptions = keyboardOptions,
            onDone = onDone,
        )
    } else {
        TextField(
            state = state,
            modifier = modifier,
            label = label,
            placeholder = hint,
            supportingText = error,
            isError = error != null,
            singleLine = input.singleLine,
            enabled = enabled,
            keyboardOptions = keyboardOptions,
            onDone = onDone,
        )
    }
}

/** What the source's code failed on a setting's text with, for [SourceTextField]'s error. */
@Composable
internal fun sourceFailureMessage(failure: Exception?): String? {
    val context = currentPlatformContext()
    val errorMessages = LocalAppUiGraph.current.sourceErrorMessages
    return remember(failure) { failure?.let { errorMessages.message(context, it) } }
}

private fun SourceEditTextInput.keyboardOptions(singleLineImeAction: ImeAction) = KeyboardOptions(
    capitalization = when (capitalization) {
        SourceTextCapitalization.None -> KeyboardCapitalization.None
        SourceTextCapitalization.Characters -> KeyboardCapitalization.Characters
        SourceTextCapitalization.Words -> KeyboardCapitalization.Words
        SourceTextCapitalization.Sentences -> KeyboardCapitalization.Sentences
    },
    autoCorrectEnabled = autoCorrect,
    keyboardType = when (keyboard) {
        SourceTextKeyboard.Text -> KeyboardType.Text
        SourceTextKeyboard.Number -> KeyboardType.Number
        SourceTextKeyboard.Decimal -> KeyboardType.Decimal
        SourceTextKeyboard.NumberPassword -> KeyboardType.NumberPassword
        SourceTextKeyboard.Phone -> KeyboardType.Phone
        SourceTextKeyboard.Password -> KeyboardType.Password
        SourceTextKeyboard.Uri -> KeyboardType.Uri
        SourceTextKeyboard.Email -> KeyboardType.Email
    },
    imeAction = if (singleLine) singleLineImeAction else ImeAction.Default,
)
