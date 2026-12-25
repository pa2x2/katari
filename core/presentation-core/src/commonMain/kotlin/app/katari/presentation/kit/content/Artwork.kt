package app.katari.presentation.kit.content

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.theme.KatariTheme

/** What artwork from data, such as a cover or an extension's icon, shows while it loads. */
@Composable
fun rememberArtworkPlaceholder(): Painter {
    val color = KatariTheme.colors.placeholder
    return remember(color) { ColorPainter(color) }
}

/** The frame of an entry's cover. */
enum class CoverFrame {
    /** In grids, headers and cards, framed with a hairline like a card. */
    Cover,

    /** Leading a row, where [Cover]'s corners or a frame would eat into the art. */
    Thumbnail,

    /** Left to the cover's container, such as a page of the year's recap. */
    None,
}

/** What shows inside a cover's frame where the cover itself doesn't. */
enum class CoverBacking {
    None,

    /** Around a cover fit inside its frame rather than cropped to it. */
    Letterbox,

    /** In place of a cover that is loading. */
    Placeholder,

    /** In a slot that has no cover, such as a match not chosen yet. */
    Empty,
}

/**
 * Clips this element to a cover's [frame], for a cover or anything standing in for one, with [backing] behind it and
 * [CoverFrame.Cover]'s hairline over it. A [raised] cover casts a shadow, such as the cover at the top of an entry. An
 * [overlay] is laid over a cover that already has its frame, such as the scrim under a title on a grid cover: it is
 * clipped to the cover's corners without drawing a frame of its own across the art.
 */
@Composable
fun Modifier.coverFrame(
    frame: CoverFrame = CoverFrame.Cover,
    backing: CoverBacking = CoverBacking.None,
    raised: Boolean = false,
    overlay: Boolean = false,
): Modifier {
    val colors = KatariTheme.colors
    val shape = frame.shape()
    val fill = when (backing) {
        CoverBacking.None -> null
        CoverBacking.Letterbox -> colors.surfaceContainerHigh
        CoverBacking.Placeholder -> colors.placeholder
        CoverBacking.Empty -> colors.surfaceContainerHighest
    }
    val hairline = KatariTheme.sizes.border
    val line = colors.outlineVariant
    return then(if (raised) Modifier.shadow(RaisedCoverElevation, shape) else Modifier)
        .clip(shape)
        // A shadow lies under the whole shape, so it shows through any part of the cover that isn't opaque, such as
        // the translucent art of a cover that failed to load.
        .then(if (raised) Modifier.background(colors.surface) else Modifier)
        .then(if (fill != null) Modifier.background(fill) else Modifier)
        .then(
            if (frame == CoverFrame.Cover && !overlay) {
                Modifier.drawWithContent {
                    drawContent()
                    val stroke = hairline.toPx()
                    val outline = shape.createOutline(
                        Size(size.width - stroke, size.height - stroke),
                        layoutDirection,
                        this,
                    )
                    translate(stroke / 2, stroke / 2) { drawOutline(outline, line, style = Stroke(stroke)) }
                }
            } else {
                Modifier
            },
        )
}

/** What [coverFrame] clips a cover to, for a press on the cover ([app.katari.presentation.kit.pointer.pressable]). */
@Composable
fun CoverFrame.shape(): Shape = when (this) {
    CoverFrame.Cover -> KatariTheme.shapes.cover
    CoverFrame.Thumbnail -> KatariTheme.shapes.coverThumbnail
    CoverFrame.None -> KatariTheme.shapes.none
}

/** Stands in for text or a detail that is still loading, sized by the caller. */
@Composable
fun Modifier.skeleton(): Modifier = clip(KatariTheme.shapes.extraSmall).background(KatariTheme.colors.placeholder)

private val RaisedCoverElevation = 8.dp
