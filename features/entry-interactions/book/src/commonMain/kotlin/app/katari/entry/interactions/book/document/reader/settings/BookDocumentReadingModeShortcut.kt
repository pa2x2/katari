package app.katari.entry.interactions.book.document.reader.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.viewer.chrome.ui.bars.ReaderChromeBottomBarAction
import app.katari.entry.viewer.chrome.ui.bars.ReaderChromeBottomBarScope
import app.katari.entry.viewer.settings.ViewerSettingBinding
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The bar's button showing the book's reading mode, which [onClick] opens the settings at, where it is changed.
 */
@Composable
internal fun ReaderChromeBottomBarScope.BookDocumentReadingModeShortcut(
    binding: ViewerSettingBinding<BookDocumentReadingMode>,
    onClick: () -> Unit,
) {
    val mode by binding.state.collectAsState()
    val description = stringResource(mode.effectiveValue.stringRes)
    ReaderChromeBottomBarAction(
        icon = mode.effectiveValue.icon,
        contentDescription = stringResource(MR.strings.pref_category_reading_mode),
        onClick = onClick,
        modifier = Modifier.semantics { stateDescription = description },
    )
}
