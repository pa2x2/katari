package eu.kanade.presentation.browse.components

import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemContent
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/*
 * What a search across sources shows without a network, in place of a card for each source that couldn't be asked. It
 * heads the flow of what was found on the device, such as in the local source, and fills the screen without any.
 */

@Composable
internal fun SearchOfflineScreen(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    ProblemContent(
        message = stringResource(MR.strings.exception_offline),
        actions = listOf(
            ProblemAction(stringResource(MR.strings.action_retry), onRetry, MaterialSymbols.Rounded.Refresh),
        ),
        modifier = modifier,
    )
}

internal fun LazyStaggeredGridScope.searchOfflineHeader(onRetry: () -> Unit) {
    item(key = SEARCH_OFFLINE_KEY, span = StaggeredGridItemSpan.FullLine) {
        NoResults(
            message = stringResource(MR.strings.exception_offline),
            reason = EmptyReason.Nothing,
            actions = listOf(EmptyScreenAction(MR.strings.action_retry, MaterialSymbols.Rounded.Refresh, onRetry)),
        )
    }
}

internal const val SEARCH_OFFLINE_KEY = "search-offline"
