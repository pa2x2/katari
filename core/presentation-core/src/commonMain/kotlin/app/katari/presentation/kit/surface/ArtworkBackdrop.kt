package app.katari.presentation.kit.surface

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import app.katari.presentation.kit.theme.LocalEInkScreen

/**
 * A picture made to be seen behind a header, such as a series' own background art above its title. It shows clear at
 * the top and breaks up into printer's dots that shrink to nothing at [end], given the backdrop's height in pixels,
 * which is where the header's text starts. Behind a transparent app bar [barHeight] tall it fades toward the
 * background, so the bar's icons read over any picture. An e-ink screen shows none.
 *
 * [image] draws the picture with the modifier it is given. Size the backdrop to the header through [modifier], such as
 * with matchParentSize, so the picture never decides the header's height. [bleed] is how far it reaches past the
 * header's sides into the insets beside a list's content, such as a camera cutout, so it runs edge to edge while the
 * header's text stays inset.
 *
 * A cover, which the header shows already, is printed by a [ScreentoneBackdrop]; behind a loading page or video goes a
 * [MediaBackdrop].
 */
@Composable
fun ArtworkBackdrop(
    modifier: Modifier = Modifier,
    barHeight: Dp,
    bleed: PaddingValues = PaddingValues(),
    end: (height: Int) -> Int = ::middle,
    image: @Composable (Modifier) -> Unit,
) {
    if (LocalEInkScreen.current) return
    var size by remember { mutableStateOf(IntSize.Zero) }
    val mask by rememberDotMask(DissolvingDots) { IntSize(size.width, end(size.height)) }
    Box(
        modifier
            .bleedSideways(bleed)
            .onSizeChanged { size = it }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                val dots = mask ?: return@drawWithContent
                clipRect(bottom = dots.height.toFloat()) {
                    this@drawWithContent.drawContent()
                    drawImage(dots, blendMode = BlendMode.DstIn)
                }
            },
    ) {
        image(
            Modifier.layout { measurable, constraints ->
                // Only as tall as what shows, or the picture's middle would lie behind the text
                val height = end(constraints.maxHeight).coerceIn(0, constraints.maxHeight)
                val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
                layout(placeable.width, height) { placeable.place(0, 0) }
            },
        )
        AppBarFade(barHeight)
    }
}

/** Solid down to its lower part, then dots. */
private object DissolvingDots : DotSize {
    override fun at(x: Float, y: Float, area: IntSize): Float = DISSOLVE_FROM * fade(y, area.height, DISSOLVE_SHARE)
}

/** Lays this out wider than its place by [bleed]'s sides, so it reaches past the content beside it to the edges. */
@Composable
internal fun Modifier.bleedSideways(bleed: PaddingValues): Modifier {
    val direction = LocalLayoutDirection.current
    val start = bleed.calculateStartPadding(direction)
    val end = bleed.calculateEndPadding(direction)
    return layout { measurable, constraints ->
        val extra = (start + end).roundToPx()
        val placeable = measurable.measure(
            constraints.copy(
                minWidth = constraints.minWidth + extra,
                maxWidth = constraints.maxWidth + extra,
            ),
        )
        layout(placeable.width - extra, placeable.height) { placeable.placeRelative(-start.roundToPx(), 0) }
    }
}

// Past touching, so the first dots to come apart only leave pinholes
private const val DISSOLVE_FROM = TOUCHING_DOTS * 1.15f
private const val DISSOLVE_SHARE = 0.5f
