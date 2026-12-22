package eu.kanade.presentation.entry.about

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.ContentCopy
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.presentation.kit.menu.DropdownMenuItem
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What the menu of a genre or a fact offers to do with its [text]. */
@Composable
internal fun SearchAndCopyItems(text: String, onSearch: (String) -> Unit, onCopy: (String) -> Unit) {
    DropdownMenuItem(
        label = stringResource(MR.strings.action_search),
        onClick = { onSearch(text) },
        icon = MaterialSymbols.Rounded.Search,
    )
    DropdownMenuItem(
        label = stringResource(MR.strings.action_copy_to_clipboard),
        onClick = { onCopy(text) },
        icon = MaterialSymbols.Rounded.ContentCopy,
    )
}
