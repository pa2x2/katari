package app.katari.core.image.draw

import androidx.compose.ui.graphics.RenderEffect

/**
 * Sharpening run over a layer's content, at [strength] from 0 (none) to 1 (strongest), or null where it does nothing or
 * [runtimeShadersSupported] is false. Contrast-adaptive: it holds back where a pixel's neighbours already differ, and
 * leaves the layer's outermost pixels as they are.
 */
fun sharpeningEffect(strength: Float): RenderEffect? {
    if (!sharpens(strength)) return null
    val program = runtimeShaderProgram(RCAS_SOURCE) ?: return null
    program.setFloat("strength", rcasStrength(strength))
    return program.effect("content")
}

/** Whether [sharpeningEffect] gives an effect for [strength] rather than null. */
fun sharpens(strength: Float): Boolean = strength > 0f && runtimeShadersSupported

/**
 * The same sharpening as [sharpeningEffect] as a video player's user shader, run on the picture at the size it is
 * shown, or null where [strength] does nothing. The player's shaders take no parameters, so [strength] is written into
 * the shader's text.
 */
fun sharpeningVideoShader(strength: Float): String? {
    if (strength <= 0f) return null
    return fsrShader(
        "RCAS",
        """
        //!HOOK OUTPUT
        //!BIND HOOKED
        //!DESC FSR 1 RCAS

        const float strength = ${rcasStrength(strength)};
        """.trimIndent(),
        glsl(RCAS_BODY),
        """
        vec4 hook() {
            return rcas(
                HOOKED_texOff(vec2(0, -1)),
                HOOKED_texOff(vec2(-1, 0)),
                HOOKED_tex(HOOKED_pos),
                HOOKED_texOff(vec2(1, 0)),
                HOOKED_texOff(vec2(0, 1))
            );
        }
        """.trimIndent(),
    )
}

private fun rcasStrength(strength: Float) = strength.coerceAtMost(1f) * STRONGEST_OVER_RCAS

// RCAS at AMD's limit only shows on a page enlarged several times; past it, edges ring a little but the change shows at
// reading size
private const val STRONGEST_OVER_RCAS = 2f

/**
 * RCAS from ffx_fsr1.h: `rcas(b, d, e, f, h)` sharpens the pixel `e` against the four around it (b above, d left, f
 * right, h below) by `strength`, which each wrapper defines.
 */
private val RCAS_BODY = """
    float4 rcas(float4 b, float4 d, float4 e, float4 f, float4 h) {
        float3 mn4 = min(min(b.rgb, d.rgb), min(f.rgb, h.rgb));
        float3 mx4 = max(max(b.rgb, d.rgb), max(f.rgb, h.rgb));
        float3 hitMin = min(mn4, e.rgb) / (4.0 * mx4 + 0.00001);
        float3 hitMax = (1.0 - max(mx4, e.rgb)) / (4.0 * mn4 - 4.0 - 0.00001);
        float3 lobeRGB = max(-hitMin, hitMax);
        float lobe = max(-0.1875, min(max(max(lobeRGB.r, lobeRGB.g), lobeRGB.b), 0.0));
        float3 c = (lobe * (b.rgb + d.rgb + f.rgb + h.rgb) + e.rgb) / (4.0 * lobe + 1.0);
        // Katari: strength scales the change linearly and may exceed 1, so the result is clamped to the pixel's alpha
        return float4(clamp(mix(e.rgb, c, strength), 0.0, e.a), e.a);
    }
""".trimIndent()

private val RCAS_SOURCE = fsrShader(
    "RCAS",
    """
    uniform shader content;
    uniform float strength;
    """.trimIndent(),
    RCAS_BODY,
    """
    half4 main(float2 p) {
        return half4(rcas(
            content.eval(p + float2(0, -1)),
            content.eval(p + float2(-1, 0)),
            content.eval(p),
            content.eval(p + float2(1, 0)),
            content.eval(p + float2(0, 1))
        ));
    }
    """.trimIndent(),
)
