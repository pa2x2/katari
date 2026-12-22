package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.core.entry.CommonEntryItemDefaults
import app.katari.presentation.kit.layout.CoverGrid
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.presentation.core.util.plus

@Composable
internal fun LazyLibraryGrid(
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    columns: GridCells,
    sizing: CoverSizing?,
    contentPadding: PaddingValues,
    content: LazyGridScope.() -> Unit,
) {
    CoverGrid(
        columns = columns,
        modifier = modifier,
        state = state,
        contentPadding = contentPadding + PaddingValues(KatariTheme.spacing.s),
        fastScroll = true,
        verticalArrangement = Arrangement.spacedBy(CommonEntryItemDefaults.GridVerticalSpacer),
        horizontalArrangement = Arrangement.spacedBy(CommonEntryItemDefaults.GridHorizontalSpacer),
        sizing = sizing,
    ) { content() }
}
