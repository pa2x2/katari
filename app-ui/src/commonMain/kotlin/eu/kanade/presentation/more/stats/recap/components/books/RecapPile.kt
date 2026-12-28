package eu.kanade.presentation.more.stats.recap.components.books

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import app.katari.presentation.kit.layout.BoxWithConstraints
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.components.recapBand
import eu.kanade.presentation.more.stats.recap.motion.recapFall
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapTitle

/**
 * Ranked titles as a pile of books on the floor, the first at the bottom, each as thick as its time. A book with little
 * time stays [thinnest], thick enough for its name.
 */
@Composable
internal fun RecapRankedPile(titles: List<StatisticsRecapTitle>, thinnest: Dp, modifier: Modifier = Modifier) {
    val formatDuration = rememberStatisticsDurationFormatter()
    Pile(modifier) { room ->
        val total = titles.sumOf { it.durationMillis }.coerceAtLeast(1L)
        val spare = (room - thinnest * titles.size).coerceAtLeast(thinnest * 0)
        titles.map { title ->
            PiledBook(
                title = title,
                thickness = minOf(thinnest, room / titles.size) + spare * (title.durationMillis / total.toFloat()),
                time = formatDuration(title.durationMillis),
            )
        }
    }
}

/**
 * Finished titles as a pile of books of one thickness, the first at the bottom. The [hidden] ones, which have no name
 * to show, lie on top as blank books.
 */
@Composable
internal fun RecapFinishedPile(titles: List<StatisticsRecapTitle>, hidden: Int, modifier: Modifier = Modifier) {
    val books = titles + List(hidden) { null }
    Pile(modifier) { room ->
        val thickness = minOf(StoryMetrics.finishedBookMax, room / books.size)
        books.map { PiledBook(it, thickness, time = null) }
    }
}

private class PiledBook(val title: StatisticsRecapTitle?, val thickness: Dp, val time: String?)

/** @param books the books from the bottom up, given the height there is for them. */
@Composable
private fun Pile(modifier: Modifier, books: @Composable (room: Dp) -> List<PiledBook>) {
    BoxWithConstraints(modifier) {
        val pile = books(minOf(maxHeight - StoryMetrics.floorHeight, StoryMetrics.pileTallest))
        val width = maxWidth
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            for (index in pile.indices.reversed()) {
                val book = pile[index]
                // Books of a pile are never flush: each is a little narrower and further to a side than the last.
                val narrower = StoryMetrics.pileNarrowing * (index * 37 % 34 / 34f)
                val shift = StoryMetrics.pileShift * ((index * 53 + 13) % 26 / 13f - 1f)
                RecapBook(
                    title = book.title,
                    thickness = book.thickness,
                    time = book.time,
                    modifier = Modifier
                        .zIndex(index.toFloat())
                        .offset(x = shift)
                        .width(width - narrower)
                        .recapFall(index, pile.size),
                )
            }
            RecapFloor()
        }
    }
}

/** The line books lie and stand on, from edge to edge of the page. */
@Composable
internal fun RecapFloor(modifier: Modifier = Modifier) {
    Box(modifier.recapBand(LocalRecapPalette.current.ink).fillMaxWidth().height(StoryMetrics.floorHeight))
}
