package eu.kanade.presentation.more.stats.recap.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import app.katari.presentation.kit.theme.StoryPalette
import app.katari.presentation.kit.window.WindowWidth
import app.katari.presentation.kit.window.currentWindowLayout
import eu.kanade.presentation.more.stats.recap.components.LocalRecapTitleTargets
import eu.kanade.presentation.more.stats.recap.motion.LocalRecapClock
import eu.kanade.presentation.more.stats.recap.page.RecapPage
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage

/**
 * The open page of a story, filling the window with its colour. A page turned to comes in like a sheet from the side
 * that was pressed, over the one before it, which gives way a little.
 *
 * @param palettes the colours of each of [pages].
 * @param around the room the controls and the system take at the window's edges.
 */
@Composable
internal fun RecapStoryPages(
    visits: RecapVisits,
    pages: List<StatisticsRecapPage>,
    palettes: List<StoryPalette>,
    periodTitle: String,
    footer: String,
    around: PaddingValues,
) {
    val window = currentWindowLayout()
    val isBook = window.width != WindowWidth.Compact && window.size.width >= window.size.height * BOOK_RATIO
    val current = visits.current
    for (visit in listOfNotNull(visits.leaving, current)) {
        key(visit) {
            // Hiding titles can leave a story with fewer pages than the one that is open.
            val index = visit.index.coerceAtMost(pages.lastIndex)
            val palette = palettes[index]
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (visit === current) Modifier.turnedIn(visit) else Modifier.givingWay(to = current))
                    .background(palette.background),
            ) {
                CompositionLocalProvider(
                    LocalRecapClock provides visit.clock,
                    LocalRecapTitleTargets provides visit.targets,
                ) {
                    RecapPageFit(isBook, around, Modifier.fillMaxSize()) { form, placed ->
                        RecapPage(pages[index], palette, periodTitle, footer, placed, form)
                    }
                }
            }
        }
    }
}

private fun Modifier.turnedIn(visit: RecapVisit): Modifier = drawWithContent {
    val covered = size.width * (1f - visit.clock.turned)
    clipRect(
        left = if (visit.forward) covered else 0f,
        right = if (visit.forward) size.width else size.width - covered,
    ) {
        this@drawWithContent.drawContent()
    }
}

private fun Modifier.givingWay(to: RecapVisit): Modifier = graphicsLayer {
    val moved = size.width * GIVES_WAY * to.clock.turned
    translationX = if (to.forward) -moved else moved
}

/** How many times as wide as tall a window is from which a page opens as a book. */
private const val BOOK_RATIO = 1.4f

/** How much of its width the page before moves by. */
private const val GIVES_WAY = 0.22f
