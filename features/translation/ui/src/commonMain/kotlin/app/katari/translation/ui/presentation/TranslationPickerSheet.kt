package app.katari.translation.ui.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import tachiyomi.core.common.preference.Preference

/**
 * A titled sheet for one of the translation pickers, such as a language or engine list. [setting] is the setting it
 * picks, where it is one, whose mark the app shows after the title.
 */
@Composable
fun TranslationPickerSheet(
    title: String,
    onDismiss: () -> Unit,
    setting: Preference<*>? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Sheet(onDismissRequest = onDismiss, frame = ScreenFrame.Wide, capHeight = true) {
        Column {
            SheetHeader(title, setting = setting)
            content()
        }
    }
}
