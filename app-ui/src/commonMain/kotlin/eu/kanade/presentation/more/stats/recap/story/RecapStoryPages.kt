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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import app.katari.presentation.kit.theme.StoryPalette
import app.katari.presentation.kit.window.WindowLayout
import app.katari.presentation.kit.window.WindowWidth
import eu.kanade.presentation.more.stats.recap.components.LocalRecapTitleTargets
import eu.kanade.presentation.more.stats.recap.motion.LocalRecapClock
import eu.kanade.presentation.more.stats.recap.page.RecapPage
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The open page of a story, filling the window with its colour. A page turned to comes in like a sheet from the side
 * that was pressed, over the one before it, which gives way a little.
 *
 * @param palettes the colours of each of [pages].
 * @param isBook whether pages open as a book, for which see [isRecapBook].
 * @param around the room the controls and the system take at the window's edges.
 */
@Composable
internal fun RecapStoryPages(
    visits: RecapVisits,
    pages: List<StatisticsRecapPage>,
    palettes: List<StoryPalette>,
    periodTitle: String,
    footer: String,
    isBook: Boolean,
    around: PaddingValues,
) {
    val current = visits.current
    val isRightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    for (visit in listOfNotNull(visits.leaving, current)) {
        key(visit) {
            // Hiding titles can leave a story with fewer pages than the one that is open.
            val index = visit.index.coerceAtMost(pages.lastIndex)
            val palette = palettes[index]
            val place = stringResource(MR.strings.page_of_pages, index + 1, pages.size)
            Box(
                Modifier
                    .fillMaxSize()
                    // A screen reader says it as the page is turned to
                    .semantics { paneTitle = place }
                    .then(
                        if (visit ===
                            current
                        ) {
                            Modifier.turnedIn(visit)
                        } else {
                            Modifier.givingWay(to = current, isRightToLeft)
                        },
                    )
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

/** Whether pages open as a book in this window, which it has to be a good deal wider than tall for. */
internal val WindowLayout.isRecapBook: Boolean
    get() = width != WindowWidth.Compact && size.width >= size.height * BOOK_RATIO

private fun Modifier.turnedIn(visit: RecapVisit): Modifier = drawWithContent {
    val covered = size.width * (1f - visit.clock.turned)
    val fromRight = visit.forward == (layoutDirection == LayoutDirection.Ltr)
    clipRect(
        left = if (fromRight) covered else 0f,
        right = if (fromRight) size.width else size.width - covered,
    ) {
        this@drawWithContent.drawContent()
    }
}

private fun Modifier.givingWay(to: RecapVisit, isRightToLeft: Boolean): Modifier = graphicsLayer {
    val moved = size.width * GIVES_WAY * to.clock.turned
    translationX = if (to.forward == isRightToLeft) moved else -moved
}

/** How many times as wide as tall a window is from which a page opens as a book. */
private const val BOOK_RATIO = 1.4f

/** How much of its width the page before moves by. */
private const val GIVES_WAY = 0.22f
