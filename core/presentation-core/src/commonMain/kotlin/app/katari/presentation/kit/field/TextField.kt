package app.katari.presentation.kit.field

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.LocalDialogConfirm
import app.katari.presentation.kit.list.LocalInDialog
import app.katari.presentation.kit.navigation.LocalScreenMainAction
import app.katari.presentation.kit.shortcut.typingFocus

/**
 * The app's text field: outlined, with an optional [label], [placeholder] and [supportingText] that turns into the
 * error message when [isError]. In a dialog it spans the dialog. A single-line field's Done key, Enter on a keyboard,
 * runs the dialog's confirm action, or on a screen with main actions the main one, while it is enabled, unless the
 * caller sets its own: `keyboardActions`, or for a field with a [TextFieldState] `onDone`, such as a sheet's button.
 * The Next key of a field with a [TextFieldState] goes on to what is below it, past a button in [trailingIcon].
 */
@Composable
fun TextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: String? = null,
    suffix: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    interactionSource: MutableInteractionSource? = null,
) {
    val behaviour = fieldBehaviour(singleLine, keyboardOptions, keyboardActions)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(behaviour.modifier).typingFocus(),
        textStyle = fieldTextStyle(),
        enabled = enabled,
        readOnly = readOnly,
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it) } },
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null) } },
        trailingIcon = trailingIcon,
        prefix = prefix?.let { { Text(it) } },
        suffix = suffix?.let { { Text(it) } },
        supportingText = supportingText?.let { { Text(it) } },
        isError = isError,
        keyboardOptions = behaviour.keyboardOptions,
        keyboardActions = behaviour.keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        interactionSource = interactionSource,
    )
}

@Composable
fun TextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: String? = null,
    suffix: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val behaviour = fieldBehaviour(singleLine, keyboardOptions, keyboardActions)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(behaviour.modifier).typingFocus(),
        textStyle = fieldTextStyle(),
        enabled = enabled,
        readOnly = readOnly,
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it) } },
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null) } },
        trailingIcon = trailingIcon,
        prefix = prefix?.let { { Text(it) } },
        suffix = suffix?.let { { Text(it) } },
        supportingText = supportingText?.let { { Text(it) } },
        isError = isError,
        keyboardOptions = behaviour.keyboardOptions,
        keyboardActions = behaviour.keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
    )
}

@Composable
fun TextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onDone: (() -> Unit)? = null,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
) {
    val behaviour = fieldBehaviour(singleLine, keyboardOptions, KeyboardActions.Default, onDone)
    OutlinedTextField(
        state = state,
        modifier = modifier.then(behaviour.modifier).typingFocus(),
        textStyle = fieldTextStyle(),
        enabled = enabled,
        inputTransformation = inputTransformation,
        outputTransformation = outputTransformation,
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it) } },
        trailingIcon = trailingIcon,
        supportingText = supportingText?.let { { Text(it) } },
        isError = isError,
        keyboardOptions = behaviour.keyboardOptions,
        onKeyboardAction = behaviour.keyboardActionHandler,
        lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
    )
}

/**
 * A password or secret field that hides what is typed. [revealed] shows it instead, typically toggled by an icon
 * button in [trailingIcon]. Its Done key works as [TextField]'s.
 */
@Composable
fun SecureTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    enabled: Boolean = true,
    revealed: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onDone: (() -> Unit)? = null,
) {
    val behaviour = fieldBehaviour(singleLine = true, keyboardOptions, KeyboardActions.Default, onDone)
    OutlinedSecureTextField(
        state = state,
        modifier = modifier.then(behaviour.modifier).typingFocus(),
        textStyle = fieldTextStyle(),
        enabled = enabled,
        label = label?.let { { Text(it) } },
        trailingIcon = trailingIcon,
        supportingText = supportingText?.let { { Text(it) } },
        isError = isError,
        textObfuscationMode = if (revealed) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
        keyboardOptions = behaviour.keyboardOptions,
        onKeyboardAction = behaviour.keyboardActionHandler,
    )
}

private class FieldBehaviour(
    val modifier: Modifier,
    val keyboardOptions: KeyboardOptions,
    callerActions: KeyboardActions,
    submit: (() -> Unit)?,
    focusManager: FocusManager,
) {
    val keyboardActions: KeyboardActions = submit?.let { KeyboardActions(onDone = { it() }) } ?: callerActions
    val keyboardActionHandler: KeyboardActionHandler? = when {
        submit != null -> KeyboardActionHandler { submit() }
        keyboardOptions.imeAction == ImeAction.Next -> KeyboardActionHandler { default ->
            if (!focusManager.moveFocus(FocusDirection.Down)) default()
        }
        else -> null
    }
}

@Composable
private fun fieldBehaviour(
    singleLine: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    onDone: (() -> Unit)? = null,
): FieldBehaviour {
    val focusManager = LocalFocusManager.current
    val inDialog = LocalInDialog.current
    val modifier = (if (inDialog) Modifier.fillMaxWidth() else Modifier).wholeAboveKeyboard()
    val submit: (() -> Unit)? = onDone ?: if (inDialog) {
        LocalDialogConfirm.current?.let { confirm -> { if (confirm.enabled) confirm.onClick() } }
    } else {
        LocalScreenMainAction.current?.let { action -> { if (action.enabled && !action.loading) action.onClick() } }
    }
    val ownAction = onDone == null &&
        (keyboardActions != KeyboardActions.Default || keyboardOptions.imeAction != ImeAction.Unspecified)
    return if (submit == null || !singleLine || ownAction) {
        FieldBehaviour(modifier, keyboardOptions, keyboardActions, submit = null, focusManager)
    } else {
        FieldBehaviour(
            modifier,
            keyboardOptions.copy(imeAction = ImeAction.Done),
            keyboardActions,
            submit,
            focusManager,
        )
    }
}
