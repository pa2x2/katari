package eu.kanade.tachiyomi.ui.browse.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.control.ConnectedToggleGroup
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The catalogue's listings under its bar: popular and latest as a connected pair and, at the end, the [searchButton]
 * for the search listing. While search results show, that button is the selected listing.
 */
@Composable
internal fun CatalogListingControls(
    listing: CatalogViewModel.Listing,
    supportsLatest: Boolean,
    searchButton: CatalogSearchButton?,
    onListingChange: (CatalogViewModel.Listing) -> Unit,
    onSearchButtonClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KatariTheme.spacing.l, vertical = KatariTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConnectedToggleGroup(
            options = listOfNotNull(
                CatalogViewModel.Listing.Popular,
                CatalogViewModel.Listing.Latest.takeIf { supportsLatest },
            ),
            selected = { it == listing },
            onClick = onListingChange,
            label = {
                stringResource(if (it == CatalogViewModel.Listing.Latest) MR.strings.latest else MR.strings.popular)
            },
        )
        if (searchButton != null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = KatariTheme.spacing.m),
                contentAlignment = Alignment.CenterEnd,
            ) {
                CatalogSearchListingButton(
                    button = searchButton,
                    selected = listing is CatalogViewModel.Listing.Search,
                    onClick = onSearchButtonClick,
                )
            }
        }
    }
}
