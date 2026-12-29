package app.katari.desktop.extension.dialog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.katari.extension.compat.ExtensionDialogContent
import app.katari.extension.compat.ExtensionDialogState
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.dialog.WebPageDialog
import app.katari.webview.jcef.surface.ChromiumExtensionPage
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_cancel
import tachiyomi.presentation.core.i18n.stringResource

/** The extensions' [dialogs] over the window's screens, each one of the app's own around what its extension shows. */
@Composable
fun ExtensionDialogsHost(dialogs: WindowExtensionDialogs) {
    val shown by dialogs.dialogs.collectAsState()
    shown.forEach { dialog ->
        key(dialog.key) {
            when (val content = dialog.state.content) {
                is ExtensionDialogContent.Page -> ExtensionPageDialog(dialog.state, content)
                is ExtensionDialogContent.Form -> ExtensionFormDialog(dialog.state, content)
            }
        }
    }
}

@Composable
private fun ExtensionPageDialog(dialog: ExtensionDialogState, content: ExtensionDialogContent.Page) {
    WebPageDialog(
        onDismissRequest = dialog.onCloseRequest,
        title = dialog.title,
        pageSize = content.area?.let { DpSize(it.width.dp, it.height.dp) },
        dismiss = dialog.cancelAction(),
        dismissOnClickOutside = dialog.canceledOnTouchOutside,
    ) { modifier ->
        ChromiumExtensionPage(content.page, content.area, content.onLaidOut, modifier)
    }
}

/** The app's own way out of a dialog whose extension gives none, null where it doesn't let the user close it. */
@Composable
internal fun ExtensionDialogState.cancelAction(): DialogAction? =
    if (cancelable) DialogAction(stringResource(MR.strings.action_cancel), onCloseRequest) else null
