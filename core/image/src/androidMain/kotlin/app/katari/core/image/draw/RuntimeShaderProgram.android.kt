package app.katari.core.image.draw

import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader as AndroidShader

actual val runtimeShadersSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

actual fun runtimeShaderProgram(source: String): RuntimeShaderProgram? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) AgslShaderProgram(source) else null

// One RuntimeShader serves every draw: setting a uniform drops its native shader, and each draw takes a new one with
// the uniforms as they are then
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class AgslShaderProgram(source: String) : RuntimeShaderProgram {
    private val program = RuntimeShader(source)

    override fun setFloat(name: String, vararg values: Float) = program.setFloatUniform(name, values)

    override fun setImage(name: String, image: ImageBitmap) {
        val pixels = BitmapShader(image.asAndroidBitmap(), AndroidShader.TileMode.CLAMP, AndroidShader.TileMode.CLAMP)
        pixels.filterMode = BitmapShader.FILTER_MODE_NEAREST
        program.setInputShader(name, pixels)
    }

    override fun shader(): Shader = program

    override fun effect(inputName: String): RenderEffect =
        AndroidRenderEffect.createRuntimeShaderEffect(program, inputName).asComposeRenderEffect()
}
