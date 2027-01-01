package eu.kanade.presentation.more.settings.screen.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.field.TextField
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.more.settings.screen.browse.extensionStoreAddress
import tachiyomi.core.common.Constants
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ExtensionStoreCreateDialog(
    onDismissRequest: () -> Unit,
    onCreate: (String) -> Unit,
    storeIndexUrls: Set<String>,
    processing: Boolean,
    errorMessage: String?,
) {
    val state = rememberTextFieldState()
    val storeAlreadyExists by remember(storeIndexUrls) {
        derivedStateOf {
            extensionStoreAddress(state.text.toString()) in storeIndexUrls
        }
    }

    val focusRequester = remember { FocusRequester() }

    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.action_addExtensionStore),
        confirm = DialogAction(
            label = stringResource(addLabel(processing)),
            onClick = { onCreate(state.text.toString()) },
            enabled = !processing && state.text.isNotBlank() && !storeAlreadyExists,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
    ) {
        TextField(
            state = state,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            label = stringResource(MR.strings.extensionStoresScreen_addStoreInput_inputLabel),
            supportingText = errorMessage
                ?: stringResource(MR.strings.extensionStoresScreen_addStore_alreadyExists).takeIf {
                    storeAlreadyExists
                },
            isError = errorMessage != null || storeAlreadyExists,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
    }

    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
    }
}

@Composable
fun ExtensionStoreDeleteDialog(
    onDismissRequest: () -> Unit,
    onDelete: (uninstallExtensions: Boolean) -> Unit,
    storeName: String,
    extensionCount: Int,
    titleCount: Int,
    everywhere: Boolean,
) {
    var uninstallExtensions by rememberSaveable { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.delete_named_title, storeName),
        icon = MaterialSymbols.Rounded.Delete,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_delete),
            onClick = {
                onDelete(uninstallExtensions)
                onDismissRequest()
            },
            destructive = true,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        content = if (extensionCount == 0) {
            null
        } else {
            {
                Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                    Text(pluralStringResource(MR.plurals.extension_store_delete_kept, extensionCount, extensionCount))
                    CheckRow(
                        title = pluralStringResource(
                            if (everywhere) {
                                MR.plurals.extension_store_delete_uninstall_everywhere
                            } else {
                                MR.plurals.extension_store_delete_uninstall
                            },
                            extensionCount,
                        ),
                        checked = uninstallExtensions,
                        onCheckedChange = { uninstallExtensions = it },
                        subtitle = if (titleCount == 0) {
                            null
                        } else {
                            pluralStringResource(MR.plurals.extension_store_delete_titles, titleCount, titleCount)
                        },
                    )
                }
            }
        },
    )
}

@Composable
fun ExtensionStoreUnsignedDialog(
    onDismissRequest: () -> Unit,
    onAdd: () -> Unit,
    storeName: String,
) {
    val uriHandler = LocalUriHandler.current
    ConfirmDialog(
        title = stringResource(MR.strings.extensionStoresScreen_addUnsignedStore_title, storeName),
        text = stringResource(MR.strings.extensionStoresScreen_addUnsignedStore_body),
        confirmLabel = stringResource(MR.strings.action_add),
        onConfirm = onAdd,
        onDismissRequest = onDismissRequest,
        learnMore = { uriHandler.openUri("${Constants.URL_DOCS}extension-compatibility/#not-signed") },
    )
}

@Composable
fun ExtensionStoreConfirmDialog(
    onDismissRequest: () -> Unit,
    onCreate: () -> Unit,
    storeIndexUrl: String,
    storeAlreadyExists: Boolean,
    processing: Boolean,
    errorMessage: String?,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.action_addExtensionStore),
        confirm = DialogAction(
            label = stringResource(addLabel(processing)),
            onClick = onCreate,
            enabled = !storeAlreadyExists && !processing,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
            Text(stringResource(MR.strings.extensionStoresScreen_addStoreDeeplink_bodyText))
            TextField(
                value = storeIndexUrl,
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                supportingText = when {
                    storeAlreadyExists -> stringResource(MR.strings.extensionStoresScreen_addStore_alreadyExists)
                    else -> errorMessage
                },
                isError = errorMessage != null || storeAlreadyExists,
                readOnly = true,
            )
        }
    }
}

private fun addLabel(processing: Boolean) = if (processing) {
    MR.strings.extensionStoresScreen_addStore_processing
} else {
    MR.strings.action_add
}
