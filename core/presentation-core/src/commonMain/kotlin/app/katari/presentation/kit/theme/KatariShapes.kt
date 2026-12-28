package app.katari.presentation.kit.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Corner shape roles, on Katari's panel scale: tighter than Material's, so cards, covers and sheets read as framed
 * panels, as on a comic page.
 */
@Immutable
internal class KatariShapes private constructor(
    val extraSmall: Shape,
    val small: Shape,
    val medium: Shape,
    val large: Shape,
    val extraLarge: Shape,
    /** [extraLarge] on the end corners only, for a tab tucked into the screen's start edge. */
    val extraLargeEnd: Shape,
    /** [extraLarge] on the start corners only, for a tab tucked into the screen's end edge. */
    val extraLargeStart: Shape,
    /** [extraLarge] on the top corners only, for a bar raised from the screen's bottom edge. */
    val extraLargeTop: Shape,
) {
    /** Entry covers in grids, headers and cards. */
    val cover: Shape get() = small

    /** Entry covers shown as a row's leading thumbnail, where [cover]'s corners would eat into the art. */
    val coverThumbnail: Shape get() = extraSmall

    /** The back of a book standing on a shelf, square where it meets the board. */
    val spine: Shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomEnd = 0.dp, bottomStart = 0.dp)

    /** Pill or circle, depending on the element's aspect. */
    val full: Shape = CircleShape

    val none: Shape = RectangleShape

    internal companion object {
        /** Handed to the Material theme, so kit components built on Material share the scale. */
        val material = Shapes(
            extraSmall = RoundedCornerShape(4.dp),
            small = RoundedCornerShape(6.dp),
            medium = RoundedCornerShape(10.dp),
            large = RoundedCornerShape(14.dp),
            extraLarge = RoundedCornerShape(20.dp),
        )

        @Composable
        @ReadOnlyComposable
        fun current(): KatariShapes {
            val shapes = MaterialTheme.shapes
            return KatariShapes(
                extraSmall = shapes.extraSmall,
                small = shapes.small,
                medium = shapes.medium,
                large = shapes.large,
                extraLarge = shapes.extraLarge,
                extraLargeEnd = shapes.extraLarge.withoutCorners(start = true),
                extraLargeStart = shapes.extraLarge.withoutCorners(start = false),
                extraLargeTop = shapes.extraLarge.copy(bottomStart = CornerSize(0), bottomEnd = CornerSize(0)),
            )
        }
    }
}

private fun CornerBasedShape.withoutCorners(start: Boolean): CornerBasedShape {
    val square = CornerSize(0)
    return if (start) copy(topStart = square, bottomStart = square) else copy(topEnd = square, bottomEnd = square)
}
