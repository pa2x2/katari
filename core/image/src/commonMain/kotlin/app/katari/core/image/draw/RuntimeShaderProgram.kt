package app.katari.core.image.draw

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader

/**
 * A shader program in SkSL, which Android runs as AGSL and the desktop through Skia, compiled once and drawn with
 * different uniforms each time. A uniform stays as set until set again, and [shader] and [effect] take the uniforms
 * as they are when called, so one program can draw several images in a frame. Used from the drawing thread only.
 */
interface RuntimeShaderProgram {
    fun setFloat(name: String, vararg values: Float)

    /**
     * Makes [image] the child shader [name], read pixel by pixel: at a pixel's centre it gives that pixel unblended,
     * and past the image's edges the nearest edge pixel.
     */
    fun setImage(name: String, image: ImageBitmap)

    fun shader(): Shader

    /** The program run over a layer's content, which it reads as the child shader [inputName]. */
    fun effect(inputName: String): RenderEffect
}

/** Whether this platform runs runtime shaders: the desktop does, Android from 13 on. */
expect val runtimeShadersSupported: Boolean

/** [source] compiled, or null where [runtimeShadersSupported] is false. Throws when the source doesn't compile. */
expect fun runtimeShaderProgram(source: String): RuntimeShaderProgram?
