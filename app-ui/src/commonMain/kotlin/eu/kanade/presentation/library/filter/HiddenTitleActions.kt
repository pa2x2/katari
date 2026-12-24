package eu.kanade.presentation.library.filter

import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.FilterListOff
import app.katari.presentation.kit.feedback.EmptyScreenAction
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.library.LibraryFiltering
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.i18n.*

/** The ways to bring back titles the library hides: resetting its filters, or turning their sources on again. */
internal class HiddenTitleActions(
    val onClearFilters: () -> Unit,
    val onTurnOffDownloadedOnly: () -> Unit,
    val onShowSources: () -> Unit,
) {
    /** The one that brings back [hidden] by filters, named [clearLabel] when it is clearing the filters. */
    fun resetFor(
        filtering: LibraryFiltering,
        hidden: List<LibraryItem>,
        clearLabel: StringResource = MR.strings.action_clear_filters,
    ): EmptyScreenAction {
        val downloadedOnly = filtering.isDownloadedOnlyHiding(hidden)
        return EmptyScreenAction(
            stringRes = if (downloadedOnly) MR.strings.action_turn_off_downloaded_only else clearLabel,
            icon = MaterialSymbols.Rounded.FilterListOff,
            onClick = if (downloadedOnly) onTurnOffDownloadedOnly else onClearFilters,
        )
    }
}
