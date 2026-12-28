package eu.kanade.presentation.more.stats.recap.components.books

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import app.katari.presentation.kit.theme.StoryBookColors
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.motion.FALL_MILLIS
import eu.kanade.presentation.more.stats.recap.motion.FALL_SEEN
import eu.kanade.presentation.more.stats.recap.motion.LocalRecapClock
import eu.kanade.presentation.more.stats.recap.motion.recapFallDelay
import eu.kanade.presentation.more.stats.recap.motion.recapFallingBook
import eu.kanade.tachiyomi.ui.stats.recap.COLORED_BOOKS
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapTitle
import kotlin.math.ceil

/**
 * More finished titles than a pile of named books holds, as several piles of thin ones without names, one for each of
 * [count], in the colours of [titles]' covers.
 */
@Composable
internal fun RecapSlabs(count: Int, titles: List<StatisticsRecapTitle>, modifier: Modifier = Modifier) {
    val colors = titles.take(COLORED_BOOKS).map {
        recapBookColor(it)
    }.ifEmpty { listOf(LocalRecapPalette.current.accent) }
    val clock = LocalRecapClock.current
    clock.expectEntranceUntil((recapFallDelay(count, count) + FALL_MILLIS).toLong())
    Column(modifier) {
        Canvas(Modifier.weight(1f).fillMaxWidth()) {
            val room = minOf(size.height, StoryMetrics.pileTallest.toPx())
            var piles = MIN_PILES
            while (piles < MAX_PILES && room / perPile(count, piles) < StoryMetrics.slabMin.toPx()) piles++
            val gap = StoryMetrics.slabPileGap.toPx()
            val pileWidth = (size.width - gap * (piles - 1)) / piles
            val thickness = room / perPile(count, piles)
            val corner = CornerRadius(StoryMetrics.slabCorner.toPx().coerceAtMost(thickness / 3f))
            val edge = StoryMetrics.bookEdge.toPx().coerceAtMost(thickness / 5f)
            repeat(count) { index ->
                val progress = if (clock.entranceSkipped) {
                    1f
                } else {
                    (clock.entranceMillis - recapFallDelay(index, count)).toFloat() / FALL_MILLIS
                }.coerceIn(0f, 1f)
                if (progress == 0f) return@repeat
                val pile = index % piles
                val level = index / piles
                val varied = index * 7919 % 97
                val width = pileWidth * (1f - varied % 11 / 100f)
                val (height, degrees) = recapFallingBook(index).at(progress)
                val topLeft = Offset(
                    x = pile * (pileWidth + gap) + (pileWidth - width) / 2f + (varied % 9 - 4).toDp().toPx(),
                    y = size.height - (level + 1) * thickness - height.toPx(),
                )
                val slab = Size(width, thickness)
                rotate(degrees, pivot = topLeft + Offset(width / 2f, thickness / 2f)) {
                    val alpha = (progress / FALL_SEEN).coerceAtMost(1f)
                    drawRoundRect(colors[(index * 5 + varied) % colors.size], topLeft, slab, corner, alpha = alpha)
                    drawRect(StoryBookColors.topEdge, topLeft, slab.copy(height = edge), alpha)
                    drawRect(
                        StoryBookColors.bottomEdge,
                        topLeft + Offset(0f, thickness - edge),
                        slab.copy(height = edge),
                        alpha,
                    )
                }
            }
        }
        RecapFloor()
    }
}

private fun perPile(count: Int, piles: Int): Int = ceil(count / piles.toFloat()).toInt()

private const val MIN_PILES = 2
private const val MAX_PILES = 5
