package eu.kanade.presentation.more.stats.recap.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.StoryTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.motion.RecapGrow
import eu.kanade.presentation.more.stats.recap.motion.RecapLetters
import eu.kanade.presentation.more.stats.recap.motion.RecapText
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapEntrance
import eu.kanade.presentation.more.stats.recap.page.LocalRecapPageForm
import eu.kanade.tachiyomi.ui.stats.recap.story.TypeShare

/**
 * The page itself divided between the entry types, each part as tall as its real share but never too thin for its name.
 * The most used type is the page; the others rise over it.
 */
@Composable
internal fun RecapTypeParts(shares: List<TypeShare>, modifier: Modifier = Modifier) {
    val palette = LocalRecapPalette.current
    val form = LocalRecapPageForm.current
    // In an open book the parts are the whole of their page, so they go on to the window's top and foot.
    val (reachAbove, reachBelow) = if (form.isBook) form.above to form.below else 0.dp to 0.dp
    BoxWithConstraints(modifier) {
        val room = maxHeight
        val total = shares.sumOf { it.durationMillis }.coerceAtLeast(1L)
        val rest = shares.drop(1).map { maxOf(StoryMetrics.typePartMin, it.durationMillis.toFloat() / total * room) }
        val heights = listOf(rest.fold(room) { left, height -> left - height }) + rest
        // Parts rise from under the foot of the picture, but reach past its sides to the window's edges.
        Column(
            Modifier.drawWithContent {
                clipRect(-OPEN, -OPEN, OPEN, size.height + reachBelow.toPx()) { this@drawWithContent.drawContent() }
            },
        ) {
            shares.forEachIndexed { index, share ->
                val rise by rememberRecapEntrance(
                    durationMillis = RISE_MILLIS,
                    delayMillis = RISE_DELAY_MILLIS + index * RISE_STEP_MILLIS,
                    easing = RecapGrow,
                )
                val colors = when (index % 3) {
                    0 -> if (form.isBook) palette else palette.copy(background = palette.shade)
                    1 -> palette.onAccent
                    else -> palette.onInk
                }
                val below = heights.drop(index).fold(reachBelow) { sum, height -> sum + height }
                StoryTheme(colors, page = true) {
                    TypePart(
                        share = share,
                        height = heights[index],
                        band = Modifier.recapBand(
                            colors.background,
                            above = if (index == 0) reachAbove else 0.dp,
                            below = if (index == shares.lastIndex) reachBelow else 0.dp,
                        ),
                        modifier = if (index == 0) {
                            Modifier
                        } else {
                            // The overshoot would open a gap under a part, so it only rises as far as its place.
                            Modifier.graphicsLayer { translationY = (1f - rise.coerceAtMost(1f)) * below.toPx() }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TypePart(share: TypeShare, height: Dp, band: Modifier, modifier: Modifier) {
    val percent = if (share.percent < 1) "<\u200A1%" else "${share.percent}%"
    val time = rememberStatisticsDurationFormatter()(share.durationMillis)
    val name = recapTypeTitles(share.type)
    val part = modifier
        .then(band)
        .fillMaxWidth()
        .height(height)
        .padding(horizontal = LocalRecapPageForm.current.sideMargin)
    if (height >= StoryMetrics.typePartTall) {
        Column(part, verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs, Alignment.CenterVertically)) {
            RecapLetters(percent, StoryLetterRole.Hero, Modifier.heightIn(max = height * TALL_SHARE))
            RecapLetters(name, StoryLetterRole.Title)
            RecapText(time, role = TextRole.Body)
        }
    } else {
        Row(
            part,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StoryMetrics.bookGap),
        ) {
            RecapLetters(percent, StoryLetterRole.Figure, Modifier.heightIn(max = height * LOW_SHARE))
            RecapLetters(name, StoryLetterRole.Heading, Modifier.weight(1f))
            RecapText(time, role = TextRole.Body)
        }
    }
}

private const val OPEN = 100_000f
private const val RISE_MILLIS = 650
private const val RISE_DELAY_MILLIS = 200
private const val RISE_STEP_MILLIS = 220

/** How much of a part's height its percentage takes. */
private const val TALL_SHARE = 0.46f
private const val LOW_SHARE = 0.72f
