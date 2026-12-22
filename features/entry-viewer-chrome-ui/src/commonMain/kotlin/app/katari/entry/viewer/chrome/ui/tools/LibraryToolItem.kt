package app.katari.entry.viewer.chrome.ui.tools

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Favorite
import app.katari.icons.materialsymbols.roundedfilled.Favorite
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A viewer's button that adds the title it shows to the library or takes it out, as [tool]. Only a title that is always
 * one chapter has it, as its details page may never open; [title] is null for a series.
 */
@Composable
fun <T : Any> libraryToolItem(tool: T, title: Entry?, onToggle: () -> Unit): ViewerToolItem<T> {
    val inLibrary = title?.favorite == true
    return ViewerToolItem(
        tool = tool,
        icon = if (inLibrary) MaterialSymbols.RoundedFilled.Favorite else MaterialSymbols.Rounded.Favorite,
        name = stringResource(if (inLibrary) MR.strings.in_library else MR.strings.add_to_library),
        onClick = onToggle,
        available = title != null,
    )
}
