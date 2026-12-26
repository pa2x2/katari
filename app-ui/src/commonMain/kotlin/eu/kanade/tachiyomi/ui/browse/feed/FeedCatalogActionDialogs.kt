package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import app.katari.entry.ui.library.ChangeCategoryDialog
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.sourcemigration.dialog.MigrateEntryDialog
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.browse.components.BrowseEntryPreviewSheet
import eu.kanade.presentation.browse.components.DuplicateDetectionLoadingDialog
import eu.kanade.presentation.entry.components.DuplicateEntrySheet
import eu.kanade.presentation.library.LibraryRemovalDialog
import eu.kanade.tachiyomi.ui.browse.catalog.CatalogViewModel
import eu.kanade.tachiyomi.ui.category.CategoryEditReturnEffect
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import eu.kanade.tachiyomi.ui.entry.merge.MergeWithSheets

/** The dialogs a feed entry's library actions open, driven by the feed's catalog action model. */
@Composable
internal fun Screen.FeedCatalogActionDialogs(
    dialog: CatalogViewModel.Dialog?,
    viewModel: CatalogViewModel,
    navigator: Navigator,
    snackbarHostState: SnackbarHostState,
) {
    MergeWithSheets(viewModel.mergeWith, snackbarHostState)
    CategoryEditReturnEffect(viewModel.categoryEditReturn)
    val onDismissRequest = viewModel::dismissDialog
    when (dialog) {
        is CatalogViewModel.Dialog.EntryPreview -> {
            BrowseEntryPreviewSheet(
                entryId = dialog.entryId,
                onLibraryAction = viewModel::confirmBrowseLibraryAction,
                onMergeAction = viewModel::showMergeTargetPicker,
                onOpenEntry = {
                    onDismissRequest()
                    navigator.push(EntryScreen(it, fromSource = true))
                },
                onDismissRequest = onDismissRequest,
            )
        }
        // Drawn where it was opened from, the feed cell or the immersive view's library button (see FeedsTab), so the
        // menu anchors there.
        is CatalogViewModel.Dialog.LibraryActionChooser -> Unit
        CatalogViewModel.Dialog.CheckingDuplicates -> DuplicateDetectionLoadingDialog()
        is CatalogViewModel.Dialog.RemoveEntry -> {
            LibraryRemovalDialog(
                removal = dialog.removal,
                onDismissRequest = onDismissRequest,
                onConfirm = { removeDownloads -> viewModel.removeFromLibrary(dialog.removal, removeDownloads) },
            )
        }
        is CatalogViewModel.Dialog.DuplicateEntry -> {
            DuplicateEntrySheet(
                duplicates = dialog.duplicates,
                onDismissRequest = onDismissRequest,
                onConfirm = { viewModel.addFavorite(dialog.entry) },
                onOpenEntry = { navigator.push(EntryScreen(it.id, fromSource = true)) },
                onMigrate = {
                    viewModel.showMigrateEntryDialog(current = it, target = dialog.entry)
                },
                onMerge = { viewModel.mergeWith.startWith(dialog.entry, it) },
            )
        }
        is CatalogViewModel.Dialog.ChangeEntryCategory -> {
            ChangeCategoryDialog(
                initialSelection = dialog.initialSelection,
                added = dialog.added,
                onDismissRequest = onDismissRequest,
                onEditCategories = { picked ->
                    viewModel.leaveToEditCategories(dialog.entries, picked)
                    navigator.push(CategoryScreen())
                },
                onConfirm = { include, _ ->
                    viewModel.addFavorites(dialog.entries, include)
                },
            )
        }
        is CatalogViewModel.Dialog.MigrateEntry -> {
            MigrateEntryDialog(
                current = dialog.current,
                target = dialog.target,
                onClickTitle = { navigator.push(EntryScreen(dialog.current.id, fromSource = true)) },
                onDismissRequest = onDismissRequest,
                onComplete = {
                    viewModel.dismissDialog()
                    navigator.push(EntryScreen(dialog.target.id, fromSource = true))
                },
            )
        }
        CatalogViewModel.Dialog.Filter,
        is CatalogViewModel.Dialog.SavePreset,
        null,
        -> Unit
    }
}
