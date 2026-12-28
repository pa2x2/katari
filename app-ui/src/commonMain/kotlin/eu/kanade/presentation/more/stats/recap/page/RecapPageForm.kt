package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.stats.recap.StoryMetrics

/**
 * How a page is laid out: upright, as it's shared, or as an open book in a wide window, its picture on the left page
 * and its words on the right.
 *
 * [beside], [above] and [below] are how far the window reaches past the page, in the page's own dp, so what runs to the
 * page's edges carries on to the window's; nothing on a shared image.
 */
@Immutable
internal data class RecapPageForm(
    val isBook: Boolean,
    val beside: Dp = 0.dp,
    val above: Dp = 0.dp,
    val below: Dp = 0.dp,
) {
    val size: DpSize get() = sizeOf(isBook)

    /** The room between the picture and the edges of the page it's on. */
    val pictureMargin: Dp get() = if (isBook) StoryMetrics.bookPictureMargin else StoryMetrics.pageSideMargin

    /** How far past the picture's page the window reaches at its end; an open book's fold is there instead. */
    val beyondEnd: Dp get() = if (isBook) 0.dp else beside

    companion object {
        val Upright = RecapPageForm(isBook = false)

        fun sizeOf(isBook: Boolean): DpSize = if (isBook) {
            DpSize(StoryMetrics.bookWidth, StoryMetrics.bookHeight)
        } else {
            DpSize(StoryMetrics.pageWidth, StoryMetrics.pageHeight)
        }
    }
}

internal val LocalRecapPageForm = staticCompositionLocalOf { RecapPageForm.Upright }
