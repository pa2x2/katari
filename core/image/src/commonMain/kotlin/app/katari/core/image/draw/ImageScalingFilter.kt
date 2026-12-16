package app.katari.core.image.draw

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas

/**
 * A shader [program] that scales decoded pixels up on screen in place of plain scaling. It reads an `image`, the
 * `origin` it starts at and the `texelsPerUnit` it is scaled by. One serves every image drawn with it, from the
 * drawing thread only.
 */
class ImageScalingFilter internal constructor(private val program: RuntimeShaderProgram) {
    private val paint = Paint().apply { isAntiAlias = false }

    /**
     * Fills the rectangle from the origin to [size] with [image] scaled up: its top-left corner at [origin] and
     * [texelsPerUnit] of its pixels to each unit across and down.
     */
    fun draw(scope: DrawScope, image: ImageBitmap, origin: Offset, texelsPerUnit: Size, size: Size) {
        program.setImage("image", image)
        program.setFloat("origin", origin.x, origin.y)
        program.setFloat("texelsPerUnit", texelsPerUnit.width, texelsPerUnit.height)
        paint.shader = program.shader()
        scope.drawIntoCanvas { it.drawRect(0f, 0f, size.width, size.height, paint) }
    }
}
