package eu.kanade.tachiyomi.ui.browse.catalog

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.selection.ItemAction
import app.katari.presentation.kit.selection.SelectionActions
import eu.kanade.presentation.entry.components.EntryActionIcons
import eu.kanade.presentation.entry.components.EntryBottomActionMenu
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun CatalogSelectionBar(visible: Boolean, onAddToLibrary: () -> Unit) {
    EntryBottomActionMenu(
        visible = visible,
        actions = SelectionActions(
            listOf(
                ItemAction(
                    label = stringResource(MR.strings.add_to_library),
                    icon = EntryActionIcons.library(favorite = false),
                    onClick = onAddToLibrary,
                ),
            ),
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
