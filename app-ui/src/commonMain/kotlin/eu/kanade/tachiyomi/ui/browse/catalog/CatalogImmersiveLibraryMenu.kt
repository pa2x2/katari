package eu.kanade.tachiyomi.ui.browse.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import eu.kanade.presentation.browse.components.CatalogEntryActionsMenu
import tachiyomi.domain.entry.model.Entry

/** The choice [CatalogViewModel.chooseLibraryAction] opens at the immersive view's library button for [entry]. */
@Composable
internal fun CatalogImmersiveLibraryMenu(viewModel: CatalogViewModel, entry: Entry) {
    val state by viewModel.state.collectAsState()
    val chooser = state.dialog as? CatalogViewModel.Dialog.LibraryActionChooser ?: return
    if (chooser.entry.id != entry.id) return
    CatalogEntryActionsMenu(
        favorite = chooser.entry.favorite,
        onDismissRequest = viewModel::dismissDialog,
        onLibraryAction = {
            viewModel.dismissDialog()
            viewModel.confirmBrowseLibraryAction(chooser.entry)
        },
        onMergeWith = { viewModel.showMergeTargetPicker(chooser.entry) }.takeIf { chooser.offersMergeWith },
        onOpen = null,
        // Keeps the controls, and so the menu, shown while the mouse rests on it
        modifier = Modifier.mediaControl(),
    )
}
