package eu.kanade.presentation.more.stats.recap.story

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import app.katari.presentation.kit.layout.BoxWithConstraints
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.page.RecapPageForm

/**
 * Shows a page as large as the window allows beside what's around it, and tells it how far the window goes on past its
 * edges. The page keeps its own fixed height, and upright its width too; only its drawing is scaled.
 *
 * @param around the room the story's controls and the system take at the window's edges. The page stays in the middle
 *   of the window between its sides, so an open book's fold is on that of a folding screen.
 * @param page is given its form and the modifier that places it.
 */
@Composable
internal fun RecapPageFit(
    isBook: Boolean,
    around: PaddingValues,
    modifier: Modifier = Modifier,
    page: @Composable (RecapPageForm, Modifier) -> Unit,
) {
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(modifier) {
        val side = maxOf(around.calculateStartPadding(direction), around.calculateEndPadding(direction))
        val top = around.calculateTopPadding()
        val height = maxHeight - top - around.calculateBottomPadding()
        // How many of the window's dp one of the page's takes
        val scale = if (isBook) {
            height / StoryMetrics.bookHeight
        } else {
            minOf((maxWidth - side * 2) / StoryMetrics.pageWidth, height / StoryMetrics.pageHeight)
        }
        val fitted = if (isBook) {
            RecapPageForm.book(
                maxWidth / scale,
                unsafeSide = side / scale,
            )
        } else {
            RecapPageForm.Upright
        }
        val size = fitted.size
        val shownTop = top + (height - size.height * scale) / 2
        val form = fitted.copy(
            beside = (maxWidth / scale - size.width) / 2 + StoryMetrics.pastWindow,
            above = shownTop / scale + StoryMetrics.pastWindow,
            below = (maxHeight - shownTop) / scale - size.height + StoryMetrics.pastWindow,
        )
        // In the window's pixels, as the page itself is laid out at another density
        val density = LocalDensity.current
        val shownWidth = with(density) { (size.width * scale).toPx() }
        val shownMiddle = with(density) { (shownTop + size.height * scale / 2).roundToPx() }
        page(
            form,
            Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints())
                val drawn = shownWidth / placeable.width
                layout(constraints.maxWidth, constraints.maxHeight) {
                    // Scaling happens around the page's middle, so its unscaled box is centred where it's shown.
                    placeable.placeWithLayer(
                        x = (constraints.maxWidth - placeable.width) / 2,
                        y = shownMiddle - placeable.height / 2,
                    ) {
                        scaleX = drawn
                        scaleY = drawn
                    }
                }
            },
        )
    }
}
