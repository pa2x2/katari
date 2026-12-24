package eu.kanade.tachiyomi.ui.entry.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.entry.ui.library.ChangeCategoryDialog
import app.katari.sourcemigration.dialog.MigrateEntryDialog
import eu.kanade.presentation.entry.components.DuplicateEntrySheet
import eu.kanade.presentation.entry.components.SetIntervalDialog
import eu.kanade.presentation.library.LibraryRemovalDialog
import eu.kanade.tachiyomi.ui.category.CategoryEditReturnEffect
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.service.nextupdate.ExpectedRelease

/**
 * Shows [model]'s dialog; [onOpenEntry] opens another entry, [onEditCategories] the category settings and [onMerge]
 * merges the entry with a library entry it duplicates.
 */
@Composable
fun EntryLibraryDialogs(
    model: EntryLibraryModel,
    expectedRelease: ExpectedRelease?,
    onOpenEntry: (Long) -> Unit,
    onEditCategories: () -> Unit,
    onMerge: (entry: Entry, duplicate: Entry) -> Unit,
) {
    CategoryEditReturnEffect(model.categoryEditReturn)
    val current by model.dialog.collectAsStateWithLifecycle()
    val onDismissRequest = { model.dismiss() }
    when (val dialog = current) {
        null -> {}
        is EntryLibraryDialog.ChangeCategory -> {
            ChangeCategoryDialog(
                initialSelection = dialog.initialSelection,
                added = dialog.added,
                onDismissRequest = onDismissRequest,
                onEditCategories = { picked ->
                    model.leaveToEditCategories(dialog.entry, picked)
                    onEditCategories()
                },
                onConfirm = { include, _ ->
                    model.moveEntryToCategoriesAndAddToLibrary(dialog.entry, include)
                },
            )
        }
        is EntryLibraryDialog.DuplicateEntry -> {
            DuplicateEntrySheet(
                duplicates = dialog.duplicates,
                onDismissRequest = onDismissRequest,
                onConfirm = model::addDespiteDuplicates,
                onOpenEntry = { onOpenEntry(it.id) },
                onMigrate = model::showMigrateDialog,
                onMerge = { onMerge(dialog.entry, it) },
            )
        }
        is EntryLibraryDialog.RemoveFromLibrary -> {
            LibraryRemovalDialog(
                removal = dialog.removal,
                onDismissRequest = onDismissRequest,
                onConfirm = { removeDownloads -> model.removeFromLibrary(dialog.removal, removeDownloads) },
            )
        }
        is EntryLibraryDialog.Migrate -> {
            MigrateEntryDialog(
                current = dialog.current,
                target = dialog.target,
                // Initiated from the context of [dialog.target] so we show [dialog.current].
                onClickTitle = { onOpenEntry(dialog.current.id) },
                onDismissRequest = onDismissRequest,
                onComplete = onDismissRequest,
            )
        }
        is EntryLibraryDialog.SetFetchInterval -> {
            SetIntervalDialog(
                interval = dialog.entry.fetchInterval,
                release = expectedRelease,
                entryType = dialog.entry.type,
                onDismissRequest = onDismissRequest,
                onValueChanged = { interval: Int -> model.setFetchInterval(dialog.entry, interval) }
                    .takeIf { model.isUpdateIntervalEnabled },
            )
        }
    }
}
