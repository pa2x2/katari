package app.katari.presentation.kit.surface

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import app.katari.presentation.kit.theme.KatariColors
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalEInkScreen
import app.katari.presentation.kit.theme.vividAt
import com.materialkolor.contrast.Contrast
import com.materialkolor.ktx.toHct
import kotlin.math.pow

/**
 * A picture printed behind a header in screentone, the dots manga is shaded with, such as a series' cover behind its
 * title. The dots have one colour of the theme and shrink to nothing at [end], given the backdrop's height in pixels,
 * which is where the header's text starts. On a dark theme they are the picture's light, on a light one its shade.
 * Without a [tone] there is no picture to print and the dots only fade. An e-ink screen shows none.
 *
 * A picture made to be seen, such as a series' own background, goes in an [ArtworkBackdrop]. Size and [bleed] work as
 * they do there.
 */
@Composable
fun ScreentoneBackdrop(
    tone: ArtworkTone?,
    modifier: Modifier = Modifier,
    bleed: PaddingValues = PaddingValues(),
    end: (height: Int) -> Int = ::middle,
) {
    if (LocalEInkScreen.current) return
    val colors = KatariTheme.colors
    val ink = remember(colors) { colors.screentoneInk() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val dots = remember(tone, colors.isDark) { if (tone == null) FadingDots else PrintedDots(tone, colors.isDark) }
    val mask by rememberDotMask(dots) { IntSize(size.width, end(size.height)) }
    val shown by animateFloatAsState(if (mask == null) 0f else 1f, KatariTheme.motion.fade(), label = "screentone")
    Box(
        modifier
            .bleedSideways(bleed)
            .onSizeChanged { size = it }
            .drawBehind { mask?.let { drawImage(it, alpha = shown, colorFilter = ColorFilter.tint(ink)) } },
    )
}

internal fun middle(height: Int): Int = height / 2

private class PrintedDots(private val tone: ArtworkTone, private val isDark: Boolean) : DotSize {
    override fun at(x: Float, y: Float, area: IntSize): Float {
        val light = tone.lightnessAt(x, y, area.width, area.height)
        val amount = if (isDark) light else 1 - light
        return LARGEST_DOT * amount.pow(DOT_GROWTH) * fade(y, area.height, PRINT_FADE)
    }
}

private object FadingDots : DotSize {
    override fun at(x: Float, y: Float, area: IntSize): Float = LARGEST_PLAIN_DOT * fade(y, area.height, 1f)
}

/** From 1 down to 0 at the bottom, over the lowest [share] of the [height]. */
internal fun fade(y: Float, height: Int, share: Float): Float = ((height - y) / (height * share)).coerceIn(0f, 1f)

/** The colour of the page's main button, as strong as a drawing behind an app bar's icons may be. */
private fun KatariColors.screentoneInk(): Color {
    val page = background.toHct().tone
    return secondaryContainer.vividAt(
        if (isDark) Contrast.lighter(page, INK_CONTRAST) else Contrast.darker(page, INK_CONTRAST),
    )
}

private const val INK_CONTRAST = 2.2

// A little short of touching, so the darkest parts still show paper between the dots
private const val LARGEST_DOT = 0.68f
private const val LARGEST_PLAIN_DOT = 0.42f

// A dot's area, not its width, is what the eye reads as a shade
private const val DOT_GROWTH = 0.575f
private const val PRINT_FADE = 0.72f
