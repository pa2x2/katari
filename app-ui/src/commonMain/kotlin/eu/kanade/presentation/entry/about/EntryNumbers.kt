package eu.kanade.presentation.entry.about

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.content.Figure
import eu.kanade.presentation.entry.components.outOfTen
import eu.kanade.presentation.util.compactCount
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** What people at its source think of the entry and how many of them read it; empty when the source says nothing. */
@Composable
internal fun entryNumbers(entry: Entry): List<Figure> {
    val rating = entry.rating?.let { rating ->
        val votes = rating.votes?.let { pluralStringResource(MR.plurals.vote_count, it, compactCount(it.toLong())) }
        Figure(
            value = rating.outOfTen(),
            label = listOfNotNull(stringResource(MR.strings.rating), votes).joinToLine(),
        )
    }
    val counts = listOf(
        MR.strings.followers to entry.counts.followers,
        MR.strings.views to entry.counts.views,
        MR.strings.likes to entry.counts.likes,
    ).mapNotNull { (label, count) -> count?.let { Figure(value = compactCount(it), label = stringResource(label)) } }
    return listOfNotNull(rating) + counts
}
