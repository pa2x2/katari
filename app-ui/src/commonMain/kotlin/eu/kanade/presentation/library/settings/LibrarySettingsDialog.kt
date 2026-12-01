package eu.kanade.presentation.library.settings

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.library.EntryLibraryFilterAvailability
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.sheet.SheetBackdrop
import app.katari.presentation.kit.sheet.TabbedSheet
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.library.LibrarySettingsViewModel
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun LibrarySettingsDialog(
    onDismissRequest: () -> Unit,
    viewModel: LibrarySettingsViewModel,
    category: Category?,
    filterAvailability: EntryLibraryFilterAvailability,
    sizing: CoverSizing,
) {
    TabbedSheet(
        onDismissRequest = onDismissRequest,
        backdrop = SheetBackdrop.Light,
        tabs = LibrarySettingsTab.entries,
        tabTitle = { stringResource(it.title) },
    ) { tab ->
        when (tab) {
            LibrarySettingsTab.Filter -> LibraryFilterPage(
                viewModel = viewModel,
                filterAvailability = filterAvailability,
            )
            LibrarySettingsTab.Sort -> LibrarySortPage(
                category = category,
                viewModel = viewModel,
                progressSummaryAvailable = filterAvailability.progressSummary.isAvailable,
            )
            LibrarySettingsTab.Display -> LibraryDisplayPage(
                viewModel = viewModel,
                sizing = sizing,
            )
            LibrarySettingsTab.Group -> LibraryGroupPage(
                viewModel = viewModel,
            )
        }
    }
}

private enum class LibrarySettingsTab(val title: StringResource) {
    Filter(MR.strings.action_filter),
    Sort(MR.strings.action_sort),
    Display(MR.strings.action_display),
    Group(MR.strings.action_group),
}
