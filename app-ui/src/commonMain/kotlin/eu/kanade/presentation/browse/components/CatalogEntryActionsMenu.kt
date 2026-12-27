package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CheckCircle
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuItem
import eu.kanade.presentation.entry.components.EntryActionIcons
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a long press on a catalogue entry offers, as a menu at the entry: the library action, merging it with a library
 * entry (null [onMergeWith] for a title already in a merge), and opening it (null [onOpen] where the title is already
 * open, such as in the immersive view), named [openLabel] for what it leads to. [onSelect] picks it as the first of
 * several, in a list that can add several at once. The caller composes it inside the entry's cell only while it is open,
 * so it anchors there.
 */
@Composable
fun CatalogEntryActionsMenu(
    favorite: Boolean,
    onDismissRequest: () -> Unit,
    onLibraryAction: () -> Unit,
    onMergeWith: (() -> Unit)?,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
    openLabel: String = stringResource(MR.strings.action_open),
    onSelect: (() -> Unit)? = null,
) {
    DropdownMenu(expanded = true, onDismissRequest = onDismissRequest, modifier = modifier) {
        DropdownMenuItem(
            label = stringResource(if (favorite) MR.strings.remove_from_library else MR.strings.add_to_library),
            onClick = onLibraryAction,
            icon = EntryActionIcons.library(favorite),
        )
        if (onMergeWith != null) {
            DropdownMenuItem(
                label = stringResource(MR.strings.action_merge_with),
                onClick = onMergeWith,
                icon = EntryActionIcons.merge,
            )
        }
        if (onOpen != null) {
            DropdownMenuItem(
                label = openLabel,
                onClick = onOpen,
                icon = EntryActionIcons.openFullEntry,
            )
        }
        if (onSelect != null) {
            DropdownMenuItem(
                label = stringResource(MR.strings.action_select),
                onClick = onSelect,
                icon = MaterialSymbols.Rounded.CheckCircle,
            )
        }
    }
}

/** What opening [entry]'s details page is called beside a tap that may open its content. */
@Composable
fun entryOpenLabel(entry: Entry): String =
    stringResource(if (entry.singleChapter) MR.strings.action_details else MR.strings.action_open)
