package eu.kanade.presentation.library.filter

import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.FilterListOff
import app.katari.presentation.kit.feedback.EmptyScreenAction
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.library.LibraryFiltering
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.i18n.*

/** The two ways to bring back what the library's filters hide. */
internal class LibraryFilterResets(
    val onClearFilters: () -> Unit,
    val onTurnOffDownloadedOnly: () -> Unit,
) {
    /** The one that brings back [hidden], named [clearLabel] when it is clearing the filters. */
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
