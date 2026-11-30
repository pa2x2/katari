package app.katari.sync.ui.signin

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Visibility
import app.katari.icons.materialsymbols.rounded.VisibilityOff
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.field.SecureTextField
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The password of a sync account, hidden until its eye button shows it. [contentType] tells autofill whether it is an
 * existing password or a new one.
 */
@Composable
internal fun PasswordField(
    state: TextFieldState,
    label: String,
    contentType: ContentType,
    supportingText: String? = null,
    isError: Boolean = false,
) {
    var hidden by rememberSaveable { mutableStateOf(true) }
    SecureTextField(
        state = state,
        modifier = Modifier.fillMaxWidth().semantics { this.contentType = contentType },
        label = label,
        supportingText = supportingText,
        isError = isError,
        revealed = !hidden,
        trailingIcon = {
            IconButton(
                icon = if (hidden) MaterialSymbols.Rounded.Visibility else MaterialSymbols.Rounded.VisibilityOff,
                contentDescription = stringResource(
                    if (hidden) MR.strings.action_show_password else MR.strings.action_hide_password,
                ),
                onClick = { hidden = !hidden },
            )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
    )
}
