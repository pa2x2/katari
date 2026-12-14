package eu.kanade.presentation.browse.components

import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.StatusLine
import app.katari.presentation.kit.mascot.PonFace
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource

internal fun searchingSources(answered: Int, total: Int): Boolean = answered < total

/** Heads the flow of source cards while sources are still answering, with Pon looking hard. */
internal fun LazyStaggeredGridScope.searchProgressLine(answered: Int, total: Int) {
    item(key = SEARCH_PROGRESS_KEY, span = StaggeredGridItemSpan.FullLine) {
        StatusLine(
            onClick = null,
            progress = { answered / total.toFloat() },
            mascot = PonFace.LookingHard,
        ) {
            Text(
                text = pluralStringResource(MR.plurals.search_sources_answered, total, answered, total),
                role = TextRole.Supporting,
            )
        }
    }
}

internal const val SEARCH_PROGRESS_KEY = "search-progress"
