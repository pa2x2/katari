package eu.kanade.presentation.entry.single

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.focus.OneTabStop
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.entry.components.preview.EntryPreviewTile
import eu.kanade.presentation.entry.components.preview.PreviewContent
import eu.kanade.presentation.entry.components.preview.PreviewSizeUi
import eu.kanade.tachiyomi.ui.entry.preview.EntryPreviewState
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The first pages of a single title, which its page always shows; a series keeps them behind its Preview header. */
@Immutable
internal class SingleTitlePages(
    val state: EntryPreviewState,
    val size: PreviewSizeUi,
    val onLoad: () -> Unit,
    val onRetry: () -> Unit,
    val onPageLoad: (Int) -> Unit,
    val onPageClick: ((Long, Int) -> Unit)?,
) {
    /** False once the title turned out to have none, so its page leaves the section out. */
    val hasContent: Boolean
        get() = state.isLoading || state.pages.isNotEmpty() || (state.error != null && state.chapterId != null)
}

/** Asks for the pages, and again once a title [locked] at its source, which has none to show, opens. */
@Composable
internal fun LoadSingleTitlePages(pages: SingleTitlePages?, locked: Boolean) {
    val offered = pages != null
    LaunchedEffect(offered, locked) { pages?.onLoad?.invoke() }
}

/** The pages in one line that scrolls sideways, on a page one column wide. */
@Composable
internal fun SingleTitlePagesStrip(pages: SingleTitlePages) {
    Column {
        RowGroupHeader(text = stringResource(MR.strings.entry_preview))
        if (pages.state.pages.isEmpty()) {
            PagesGrid(pages)
        } else {
            OneTabStop {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = KatariTheme.spacing.contentInset),
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                ) {
                    items(pages.state.pages, key = { it.page.index }) { page ->
                        EntryPreviewTile(
                            previewPage = page,
                            chapterId = pages.state.chapterId,
                            onPageLoad = pages.onPageLoad,
                            onPageClick = pages.onPageClick,
                            modifier = Modifier.width(pages.size.tileWidth),
                        )
                    }
                }
            }
        }
    }
}

/** The pages in lines, in a pane of their own beside the title. */
@Composable
internal fun PagesGrid(pages: SingleTitlePages) {
    PreviewContent(
        state = pages.state,
        size = pages.size,
        onRetry = pages.onRetry,
        onPageLoad = pages.onPageLoad,
        onPageClick = pages.onPageClick,
        modifier = Modifier.padding(horizontal = KatariTheme.spacing.contentInset),
    )
}
