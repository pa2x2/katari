package app.katari.core.image.draw

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode

actual val runtimeShadersSupported: Boolean = true

actual fun runtimeShaderProgram(source: String): RuntimeShaderProgram? = SkslShaderProgram(source)

private class SkslShaderProgram(source: String) : RuntimeShaderProgram {
    private val program = RuntimeShaderBuilder(RuntimeEffect.makeForShader(source))

    override fun setFloat(name: String, vararg values: Float) = program.uniform(name, values)

    override fun setImage(name: String, image: ImageBitmap) = program.child(
        name,
        image.asSkiaBitmap().makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.DEFAULT),
    )

    override fun shader(): Shader = program.makeShader().asComposeShader()

    override fun effect(inputName: String): RenderEffect =
        ImageFilter.makeRuntimeShader(program, inputName, null).asComposeRenderEffect()
}
