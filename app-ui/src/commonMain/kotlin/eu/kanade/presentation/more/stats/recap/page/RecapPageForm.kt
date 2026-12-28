package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.stats.recap.StoryMetrics

/**
 * How a page of [size] is laid out: upright, as it's shared, or as an open book in a wide window, its picture on the
 * left page and its words on the right.
 *
 * [beside], [above] and [below] are how far the window reaches past the page, in the page's own dp, so what runs to the
 * page's edges carries on to the window's; nothing on a shared image.
 */
@Immutable
internal data class RecapPageForm(
    val isBook: Boolean,
    val size: DpSize,
    /** The room between a picture or words and the edges of the page they're on. */
    val sideMargin: Dp,
    val beside: Dp = 0.dp,
    val above: Dp = 0.dp,
    val below: Dp = 0.dp,
) {
    /** How far past the picture's page the window reaches at its end; an open book's other page is there instead. */
    val beyondEnd: Dp get() = if (isBook) 0.dp else beside

    companion object {
        val Upright = RecapPageForm(
            isBook = false,
            size = DpSize(StoryMetrics.pageWidth, StoryMetrics.pageHeight),
            sideMargin = StoryMetrics.pageSideMargin,
        )

        /**
         * An open book of [width], which is all of the window's.
         *
         * @param unsafeSide how much of each side the system may cover.
         */
        fun book(width: Dp, unsafeSide: Dp): RecapPageForm {
            val halfWidth = width / 2
            return RecapPageForm(
                isBook = true,
                size = DpSize(width, StoryMetrics.bookHeight),
                sideMargin = maxOf(
                    StoryMetrics.bookSideMargin + unsafeSide,
                    (halfWidth - StoryMetrics.bookContentMax) / 2,
                ),
            )
        }
    }
}

internal val LocalRecapPageForm = staticCompositionLocalOf { RecapPageForm.Upright }
