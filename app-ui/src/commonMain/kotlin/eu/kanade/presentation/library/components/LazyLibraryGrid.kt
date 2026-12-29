package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.ui.grid.CommonEntryItemDefaults
import app.katari.presentation.kit.layout.CoverGrid
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.theme.KatariTheme

@Composable
internal fun LazyLibraryGrid(
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    columns: GridCells,
    sizing: CoverSizing?,
    contentPadding: PaddingValues,
    /** Shown across the grid after its last item. */
    end: (@Composable () -> Unit)?,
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
    ) {
        content()
        libraryEnd(end)
    }
}

/** What a page shows across the grid after its last item. */
internal fun LazyGridScope.libraryEnd(end: (@Composable () -> Unit)?) {
    if (end == null) return
    item(key = LIBRARY_END_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = LIBRARY_END_KEY) {
        Box(itemMotion().padding(horizontal = KatariTheme.spacing.xs)) { end() }
    }
}

internal const val LIBRARY_END_KEY = "library_end"
