package eu.kanade.presentation.more.stats.recap.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.CoverLettering
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.COVER_RATIO
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.components.RecapCover
import eu.kanade.presentation.more.stats.recap.motion.LocalRecapClock
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapTitle
import kotlin.math.ceil

/**
 * The period's covers as tilted rows drifting towards the start edge, each at its own speed, without end. A row repeats its
 * covers to fill the width, so a handful of titles still makes a full wall. The wall fades out at its top and bottom
 * into the page's background.
 */
@Composable
internal fun RecapCoverWall(covers: List<StatisticsRecapTitle>) {
    val clock = LocalRecapClock.current
    val isRightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    val form = LocalRecapPageForm.current
    val pageHeight = if (form.isBook) form.size.height + form.below else form.size.height * UPRIGHT_SHARE
    val height = pageHeight + form.above
    val pageWidth = if (form.isBook) form.size.width / 2 else form.size.width
    val width = pageWidth + form.beside + form.beyondEnd
    // Tilted, a row starts higher at one end than at the other, by more the wider the wall is.
    val rowHeight = COVER_WIDTH / COVER_RATIO + GAP
    val rowCount = ceil((height + width * WALL_LEAN) / rowHeight).toInt()
    val wallWidth = width * WALL_OVERREACH
    val rows = remember(covers, rowCount) { wallRows(covers, rowCount) }
    // Only the mask's alpha matters to the blend, so any opaque colour serves for the solid middle.
    val opaque = LocalRecapPalette.current.background
    val fadeMask = remember(opaque) {
        Brush.verticalGradient(
            0f to Color.Transparent,
            FADE_IN_END to opaque,
            FADE_OUT_START to opaque,
            1f to Color.Transparent,
        )
    }
    Box(
        Modifier
            .offset(x = -form.beside, y = -form.above)
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .size(width, height)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                clip = true
                alpha = WALL_ALPHA
            }
            .drawWithContent {
                drawContent()
                drawRect(fadeMask, blendMode = BlendMode.DstIn)
            },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(GAP),
            modifier = Modifier.align(
                Alignment.Center,
            ).requiredWidth(wallWidth).wrapContentHeight(unbounded = true).rotate(WALL_TILT),
        ) {
            rows.forEachIndexed { row, rowCovers ->
                val loop = (COVER_WIDTH + GAP) * rowCovers.size
                val copies = ceil(wallWidth / loop).toInt() + 1
                Row(
                    horizontalArrangement = Arrangement.spacedBy(GAP),
                    modifier = Modifier
                        .wrapContentWidth(Alignment.Start, unbounded = true)
                        .graphicsLayer {
                            val travelled = ROW_STARTS[row % ROW_STARTS.size] +
                                clock.ambientMillis * ROW_SPEEDS[row % ROW_SPEEDS.size] / 1000f
                            val drifted = (travelled % loop.value).dp.toPx()
                            translationX = if (isRightToLeft) drifted else -drifted
                        },
                ) {
                    repeat(copies) {
                        rowCovers.forEach { RecapCover(it, width = COVER_WIDTH, lettering = CoverLettering.Title()) }
                    }
                }
            }
        }
    }
}

/**
 * Splits [covers] into the wall's rows. With enough titles each shows once; with fewer, every row holds all of them,
 * starting a third further along than the row above so neighbouring rows don't line up.
 */
private fun <T> wallRows(covers: List<T>, count: Int): List<List<T>> {
    if (covers.isEmpty()) return emptyList()
    if (covers.size >= count * MIN_ROW_COVERS) return covers.chunked(ceil(covers.size / count.toFloat()).toInt())
    return List(count) { row -> List(covers.size) { covers[(it + row * covers.size / ROWS_APART) % covers.size] } }
}

private const val ROWS_APART = 3
private const val MIN_ROW_COVERS = 4
private const val WALL_ALPHA = 0.6f
private const val WALL_TILT = -8f

/** How much further one end of the tilted wall is down than the other, against its width. */
private const val WALL_LEAN = 0.14f

/** How far the wall is wider than what shows of it, so its tilted rows reach past both edges. */
private const val WALL_OVERREACH = 1.3f

/** How much of an upright page, from the top, the wall takes. */
private const val UPRIGHT_SHARE = 0.56f
private val COVER_WIDTH = StoryMetrics.coverWall
private val GAP = KatariTheme.spacing.m

/** Where each row starts, in dp, and how fast it drifts, in dp per second, so the rows move apart rather than as one. */
private val ROW_STARTS = listOf(0f, 36f, 18f)
private val ROW_SPEEDS = listOf(12f, 17f, 9f)

/** Where the wall has faded in from its top and starts fading out towards its foot, as fractions of its height. */
private const val FADE_IN_END = 0.16f
private const val FADE_OUT_START = 0.72f
