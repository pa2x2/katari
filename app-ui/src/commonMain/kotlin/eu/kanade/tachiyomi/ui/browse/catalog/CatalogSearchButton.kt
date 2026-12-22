package eu.kanade.tachiyomi.ui.browse.catalog

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What the button after Popular and Latest offers for the search listing. */
internal sealed interface CatalogSearchButton {
    /** Opens the filter sheet, counting the filters that differ from the source defaults. */
    data class Filters(val changedCount: Int) : CatalogSearchButton

    /** Returns to the search for [query] on a source with no filters to edit. */
    data class Query(val query: String) : CatalogSearchButton
}

/**
 * The source's filters when it has some, otherwise the current or set-aside search for a query, if there is one.
 * Nothing shows until the filters first load, so a source with filters never shows its query in their place.
 */
internal fun CatalogViewModel.State.searchButton(
    changedFilterCount: Int,
): CatalogSearchButton? = when (filtersOffered) {
    true -> CatalogSearchButton.Filters(changedFilterCount)
    false -> ((listing as? CatalogViewModel.Listing.Search) ?: restorableSearch)
        ?.query
        ?.takeIf { it.isNotBlank() }
        ?.let(CatalogSearchButton::Query)
    null -> null
}

/** Filled as anything picked while the search results show, as the listing in effect, and outlined otherwise. */
@Composable
internal fun CatalogSearchListingButton(
    button: CatalogSearchButton,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val style = if (selected) ButtonStyle.Tonal else ButtonStyle.Outlined
    when (button) {
        is CatalogSearchButton.Filters -> {
            val changedCount = button.changedCount
            val description = stringResource(MR.strings.filter_changed_count_description, changedCount)
            Button(
                label = if (changedCount > 0) {
                    stringResource(MR.strings.action_filter_count, changedCount)
                } else {
                    stringResource(MR.strings.action_filter)
                },
                onClick = onClick,
                modifier = Modifier.semantics {
                    this.selected = selected
                    if (changedCount > 0) stateDescription = description
                },
                style = style,
                icon = MaterialSymbols.Rounded.FilterList,
            )
        }
        is CatalogSearchButton.Query -> Button(
            label = button.query,
            onClick = onClick,
            modifier = Modifier.semantics { this.selected = selected },
            style = style,
            icon = MaterialSymbols.Rounded.Search,
            labelFromContent = true,
        )
    }
}
