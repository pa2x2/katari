package eu.kanade.presentation.browse.components

import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.TravelExplore
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.NoResults
import tachiyomi.i18n.*

/*
 * What a search across sources shows once every source has answered and none found anything: the searching Pon, with
 * a way to ask every source while only pinned ones were asked. Sources that failed stay listed so their errors stay
 * in view, so with failures it heads the flow of their cards, and without any it fills the screen.
 */

@Composable
internal fun NothingFoundScreen(onSearchAllSources: (() -> Unit)?, modifier: Modifier = Modifier) {
    EmptyScreen(
        stringRes = MR.strings.no_results_found,
        modifier = modifier,
        reason = EmptyReason.NoMatch,
        actions = searchAllSourcesActions(onSearchAllSources),
    )
}

internal fun LazyStaggeredGridScope.nothingFoundHeader(onSearchAllSources: (() -> Unit)?) {
    item(key = NOTHING_FOUND_KEY, span = StaggeredGridItemSpan.FullLine) {
        NoResults(actions = searchAllSourcesActions(onSearchAllSources))
    }
}

internal const val NOTHING_FOUND_KEY = "nothing-found"

private fun searchAllSourcesActions(onSearchAllSources: (() -> Unit)?) = onSearchAllSources?.let {
    listOf(EmptyScreenAction(MR.strings.action_search_all_sources, MaterialSymbols.Rounded.TravelExplore, it))
}
