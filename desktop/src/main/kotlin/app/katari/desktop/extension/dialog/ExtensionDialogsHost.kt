package app.katari.desktop.extension.dialog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.dialog.WebPageDialog
import app.katari.webview.jcef.surface.ChromiumExtensionPage
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_cancel
import tachiyomi.presentation.core.i18n.stringResource

/** The extensions' [dialogs] over the window's screens, each the app's dialog around its extension's page. */
@Composable
fun ExtensionDialogsHost(dialogs: WindowExtensionDialogs) {
    val shown by dialogs.dialogs.collectAsState()
    shown.forEach { dialog ->
        key(dialog.key) {
            val state = dialog.state
            WebPageDialog(
                onDismissRequest = dialog.listener::onCloseRequest,
                title = state.title,
                pageSize = state.area?.let { DpSize(it.width.dp, it.height.dp) },
                dismiss = DialogAction(stringResource(MR.strings.action_cancel), dialog.listener::onCloseRequest)
                    .takeIf { state.cancelable },
                dismissOnClickOutside = state.canceledOnTouchOutside,
            ) { modifier ->
                ChromiumExtensionPage(state.page, state.area, dialog.listener::onPageLaidOut, modifier)
            }
        }
    }
}
