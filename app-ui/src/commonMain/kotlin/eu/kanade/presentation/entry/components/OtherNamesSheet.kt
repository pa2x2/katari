package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.ContentCopy
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The other [names] of the entry shown as [entryTitle]; selecting one opens what can be done with it. */
@Composable
fun OtherNamesSheet(
    entryTitle: String,
    names: List<String>,
    onSearch: (String) -> Unit,
    onCopy: (String) -> Unit,
    onSetAsDisplayName: ((String) -> Unit)?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Sheet(onDismissRequest = onDismissRequest, modifier = modifier) {
        Column {
            SheetHeader(title = stringResource(MR.strings.other_names_title), subtitle = entryTitle)
            RowList(
                modifier = Modifier.weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = KatariTheme.spacing.m),
            ) {
                rowGroupItems(names, key = { it }) { name ->
                    OtherNameRow(
                        name = name,
                        onSearch = { onSearch(name) },
                        onCopy = { onCopy(name) },
                        onSetAsDisplayName = onSetAsDisplayName?.let { { it(name) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun OtherNameRow(
    name: String,
    onSearch: () -> Unit,
    onCopy: () -> Unit,
    onSetAsDisplayName: (() -> Unit)?,
) {
    var showMenu by remember { mutableStateOf(false) }
    ContextMenuBox(menu = { close -> OtherNameMenuItems(close, onSearch, onCopy, onSetAsDisplayName) }) {
        Box {
            SettingsRow(title = name, onClick = { showMenu = true })
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                OtherNameMenuItems({ showMenu = false }, onSearch, onCopy, onSetAsDisplayName)
            }
        }
    }
}

@Composable
private fun OtherNameMenuItems(
    close: () -> Unit,
    onSearch: () -> Unit,
    onCopy: () -> Unit,
    onSetAsDisplayName: (() -> Unit)?,
) {
    DropdownMenuItem(
        label = stringResource(MR.strings.action_search),
        onClick = {
            close()
            onSearch()
        },
        icon = MaterialSymbols.Rounded.Search,
    )
    DropdownMenuItem(
        label = stringResource(MR.strings.action_copy_to_clipboard),
        onClick = {
            close()
            onCopy()
        },
        icon = MaterialSymbols.Rounded.ContentCopy,
    )
    if (onSetAsDisplayName != null) {
        DropdownMenuItem(
            label = stringResource(MR.strings.action_set_as_display_name),
            onClick = {
                close()
                onSetAsDisplayName()
            },
            icon = MaterialSymbols.Rounded.Edit,
        )
    }
}
