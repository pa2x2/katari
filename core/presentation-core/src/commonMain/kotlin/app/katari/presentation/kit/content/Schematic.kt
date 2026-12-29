package app.katari.presentation.kit.content

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.SHAPE_CONTRAST
import app.katari.presentation.kit.theme.readableOn
import app.katari.presentation.kit.theme.vividAt

/**
 * The blocks a schematic is drawn with: a miniature of a layout, such as a library display mode's preview beside its
 * setting. Each part has its own fill and corners, so every schematic in the app reads alike.
 */
enum class SchematicPart {
    /** The schematic's background. */
    Backdrop,

    /** A region of the layout, such as a section of the screen. */
    Panel,

    /** An item, such as an entry's cover or card. */
    Block,

    /** Artwork inside a [Block]. */
    BlockArt,

    /** A line of text inside a [Block]. */
    BlockLine,

    /** A line of text on the [Backdrop]. */
    Line,

    /** Text that stands out, such as a heading. */
    Accent,
}

/**
 * Draws this element as [part] of a schematic. Themes set their containers and surfaces too close together for one to
 * show on the other, and some use one colour for the accent and its container, so each part steps away from the fill it
 * lies on.
 */
@Composable
fun Modifier.schematic(part: SchematicPart): Modifier {
    val colors = KatariTheme.colors
    val shapes = KatariTheme.shapes
    val backdrop = colors.surfaceVariant
    val block = colors.primaryContainer.readableOn(backdrop, SHAPE_CONTRAST).vividAt()
    val (fill, shape) = when (part) {
        SchematicPart.Backdrop -> backdrop to shapes.small
        SchematicPart.Panel -> colors.surfaceContainerHighest to shapes.small
        SchematicPart.Block -> block to shapes.extraSmall
        SchematicPart.BlockArt -> colors.primary.readableOn(block, SHAPE_CONTRAST) to shapes.extraSmall
        SchematicPart.BlockLine -> colors.onPrimaryContainer.readableOn(block, SHAPE_CONTRAST) to shapes.full
        SchematicPart.Line -> colors.onSurfaceVariant.readableOn(backdrop) to shapes.full
        SchematicPart.Accent -> colors.primary.readableOn(backdrop, SHAPE_CONTRAST) to shapes.full
    }
    return clip(shape).background(fill)
}
