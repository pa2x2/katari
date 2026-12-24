package app.katari.entry.interactions.book.document.reader.search

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.KeyboardArrowDown
import app.katari.icons.materialsymbols.rounded.KeyboardArrowUp
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.navigation.SearchToolbar
import app.katari.presentation.kit.navigation.ViewerPanel
import app.katari.presentation.kit.navigation.ViewerPanelBackdrop
import app.katari.presentation.kit.navigation.ViewerPanelEdge
import app.katari.presentation.kit.surface.OverlayPill
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.WindowWidth
import app.katari.presentation.kit.window.currentWindowLayout
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The reader's top panel while searching: the query with a "1 of 2" counter and the previous and next match, and once
 * something is typed, Search all chapters in a pill beneath. In a compact window the counter and the matches move into
 * that pill, so the query keeps the field's width. In a book of [oneChapter] the query covers the whole book
 * already, so the pill offers the list of its matches.
 */
@Composable
internal fun BookDocumentReaderSearchBar(
    search: BookDocumentChapterSearch,
    oneChapter: Boolean,
    onStep: (forward: Boolean) -> Unit,
    onSearchAllChapters: () -> Unit,
    onClose: () -> Unit,
) {
    val query = search.query.orEmpty()
    val matchCount = search.matches.size
    val counter = if (query.isBlank()) {
        null
    } else {
        stringResource(MR.strings.position_of_count, search.currentIndex + 1, matchCount)
    }
    val matchesBeneath = currentWindowLayout().width == WindowWidth.Compact
    ViewerPanel(
        edge = ViewerPanelEdge.Top,
        backdrop = ViewerPanelBackdrop.Pages,
        attached = {
            if (counter != null) {
                OverlayPill {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            label = stringResource(
                                if (oneChapter) {
                                    MR.strings.book_reader_search_show_all
                                } else {
                                    MR.strings.book_reader_search_all_chapters
                                },
                            ),
                            onClick = onSearchAllChapters,
                            modifier = Modifier.weight(1f, fill = false),
                            style = ButtonStyle.Text,
                            icon = MaterialSymbols.Rounded.Search,
                        )
                        if (matchesBeneath) {
                            Text(counter, role = TextRole.Label, tone = ContentTone.Secondary)
                            MatchSteps(enabled = matchCount > 0, onStep = onStep)
                        }
                    }
                }
            }
        },
    ) {
        SearchToolbar(
            searchQuery = query,
            onChangeSearchQuery = { value -> if (value == null) onClose() else search.changeQuery(value) },
            placeholderText = stringResource(MR.strings.book_reader_search_hint),
            onClickCloseSearch = onClose,
            matchCounter = counter.takeUnless { matchesBeneath },
            onStepMatch = { forward -> if (matchCount > 0) onStep(forward) },
            actions = { if (!matchesBeneath) MatchSteps(enabled = matchCount > 0, onStep = onStep) },
        )
    }
}

@Composable
private fun MatchSteps(enabled: Boolean, onStep: (forward: Boolean) -> Unit) {
    IconButton(
        icon = MaterialSymbols.Rounded.KeyboardArrowUp,
        contentDescription = stringResource(MR.strings.action_previous_match),
        onClick = { onStep(false) },
        enabled = enabled,
    )
    IconButton(
        icon = MaterialSymbols.Rounded.KeyboardArrowDown,
        contentDescription = stringResource(MR.strings.action_next_match),
        onClick = { onStep(true) },
        enabled = enabled,
    )
}
