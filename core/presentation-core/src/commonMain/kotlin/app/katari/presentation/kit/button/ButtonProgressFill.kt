package app.katari.presentation.kit.button

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.MIN_HUED_CHROMA
import app.katari.presentation.kit.theme.TEXT_CONTRAST
import app.katari.presentation.kit.theme.readableOn
import com.materialkolor.contrast.Contrast
import com.materialkolor.hct.Hct
import com.materialkolor.ktx.toColor
import com.materialkolor.ktx.toHct
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

/** The colours of a button that fills with progress: the part done, the [rest] of it, and what reads on both. */
internal class ProgressFillColors(val done: Color, val rest: Color, val content: Color)

/**
 * The two parts of a button of [container] and [content], both in the container's own hue: the part done a step toward
 * the content, the rest away from it, so the content keeps its contrast on either and the rest still stands out from
 * the page.
 */
@Composable
internal fun rememberProgressFillColors(container: Color, content: Color): ProgressFillColors =
    remember(container, content) {
        val hct = container.toHct()
        val contentIsLighter = content.toHct().tone > hct.tone
        val done = if (contentIsLighter) {
            (hct.tone + DONE_STEP).coerceAtMost(maxOf(hct.tone, LIGHTEST_UNDER_WHITE))
        } else {
            (hct.tone - DONE_STEP).coerceAtLeast(minOf(hct.tone, DARKEST_UNDER_BLACK))
        }
        val rest = if (contentIsLighter) done - PARTS_APART else done + PARTS_APART
        // A pale container only darkened turns grey, which reads as a disabled button
        val doneChroma = if (hct.chroma < MIN_HUED_CHROMA) {
            hct.chroma
        } else {
            maxOf(hct.chroma, minOf(hct.chroma * CHROMA_GAIN, DONE_CHROMA))
        }
        val doneColor = Hct.from(hct.hue, doneChroma, done).toColor()
        ProgressFillColors(
            done = doneColor,
            rest = Hct.from(hct.hue, hct.chroma, rest.coerceIn(0.0, 100.0)).toColor(),
            content = content.readableOn(doneColor),
        )
    }

/**
 * Draws the button's container in place of its own, filled up to [progress] from the side reading starts on, and tells
 * accessibility services how far that is.
 */
@Composable
internal fun Modifier.progressFill(
    progress: Float,
    colors: ProgressFillColors,
    shape: Shape,
    elevation: Dp,
): Modifier {
    val shown by animateFloatAsState(progress, KatariTheme.motion.fade(), label = "progress")
    val description = stringResource(MR.strings.percent, (progress * 100).roundToInt())
    return semantics { stateDescription = description }
        .shadow(elevation, shape, clip = false)
        .drawWithCache {
            val container = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
            onDrawBehind {
                drawPath(container, colors.rest)
                val done = size.width * shown
                val start = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - done
                clipPath(container) { drawRect(colors.done, Offset(start, 0f), Size(done, size.height)) }
            }
        }
}

private const val DONE_STEP = 12.0

private const val PARTS_APART = 16.0

private const val DONE_CHROMA = 30.0
private const val CHROMA_GAIN = 3.0

// How far the part done may go while white or black still reads on it. The margin is for rounding: at the bare limit the
// content would turn to the other side, where it doesn't read on the rest
private const val LIMIT_CONTRAST = TEXT_CONTRAST + 0.2
private val LIGHTEST_UNDER_WHITE = Contrast.darker(100.0, LIMIT_CONTRAST)
private val DARKEST_UNDER_BLACK = Contrast.lighter(0.0, LIMIT_CONTRAST)
