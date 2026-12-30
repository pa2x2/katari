package app.katari.presentation.kit.dialog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.DialogProperties
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.presentation.kit.window.surfaceWidths

/**
 * The app's [Dialog] around a web page that something other than the app puts up, such as an extension's check that
 * needs a person. A page has no size of its own, so [page] fills the content area, as tall as the dialog is wide. Given
 * a [pageSize], such as that of a captcha cut out of its page, it is shown at that size in the middle, or smaller where
 * the window hasn't the room, and the dialog is only wider than others where the page needs it. The user can close it
 * only where it has a [dismiss] action, then also by back or Esc and, with [dismissOnClickOutside], by clicking outside
 * it.
 */
@Composable
fun WebPageDialog(
    onDismissRequest: () -> Unit,
    title: String?,
    pageSize: DpSize?,
    dismiss: DialogAction?,
    dismissOnClickOutside: Boolean,
    page: @Composable (Modifier) -> Unit,
) {
    val widths = currentWindowLayout().surfaceWidths
    Dialog(
        onDismissRequest = onDismissRequest,
        title = title,
        confirm = null,
        maxWidth = pageSize?.let { (it.width + DialogPadding * 2).coerceIn(widths.dialog, widths.panel) }
            ?: widths.dialog,
        dismiss = dismiss,
        properties = DialogProperties(
            dismissOnBackPress = dismiss != null,
            dismissOnClickOutside = dismiss != null && dismissOnClickOutside,
        ),
    ) {
        if (pageSize == null) {
            page(Modifier.fillMaxWidth().aspectRatio(1f))
        } else {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                page(Modifier.widthIn(max = pageSize.width).aspectRatio(pageSize.width / pageSize.height))
            }
        }
    }
}
