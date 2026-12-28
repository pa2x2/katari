package app.katari.presentation.kit.progress

import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.TransformResult

/** The side of the square the shapes are drawn in, centred on zero. */
internal const val LEAF_SHAPE_SIZE = 100f

/** Pon's leaf, leaning as it does on Pon's head. */
private val Leaf = shape(
    Corner(35f, -37f, 3f),
    Corner(30f, 14f, 46f),
    Corner(-37f, 33f, 3f),
    Corner(-26f, -24f, 46f),
)

/** An open book from the front, its spine the dip in the middle. */
private val Book = shape(
    Corner(-47f, -27f, 6f),
    Corner(-13f, -33f, 14f),
    Corner(0f, -22f, 3f),
    Corner(13f, -33f, 14f),
    Corner(47f, -27f, 6f),
    Corner(47f, 28f, 6f),
    Corner(13f, 22f, 14f),
    Corner(0f, 34f, 3f),
    Corner(-13f, 22f, 14f),
    Corner(-47f, 28f, 6f),
)

private val PlayButton = shape(
    Corner(48f, 0f, 9f),
    Corner(-32f, 45f, 9f),
    Corner(-32f, -45f, 9f),
)

/** A comic panel with slanted sides. */
private val Panel = shape(
    Corner(46f, -38f, 4f),
    Corner(34f, 38f, 4f),
    Corner(-46f, 38f, 4f),
    Corner(-34f, -38f, 4f),
)

/** How far the drawing turns while one shape becomes the next. */
internal const val LEAF_TURN_DEGREES = 180f

/** Each shape becoming the next, which is upside down, so that it stands upright once the drawing has turned. */
internal val LeafTurns: List<Morph> = listOf(Leaf, Book, PlayButton, Panel).let { shapes ->
    shapes.mapIndexed { index, shape ->
        Morph(shape, shapes[(index + 1) % shapes.size].transformed { x, y -> TransformResult(-x, -y) })
    }
}

private class Corner(val x: Float, val y: Float, val radius: Float)

private fun shape(vararg corners: Corner) = RoundedPolygon(
    vertices = corners.flatMap { listOf(it.x, it.y) }.toFloatArray(),
    perVertexRounding = corners.map { CornerRounding(it.radius) },
    centerX = 0f,
    centerY = 0f,
)
