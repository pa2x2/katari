package app.katari.core.image.draw

import androidx.compose.ui.graphics.RenderEffect

/**
 * Sharpening run over a layer's content as it reaches the screen, at [strength] from 0 (none) to 1 (strongest), or
 * null where it does nothing or [runtimeShadersSupported] is false. Contrast-adaptive: it holds back where a pixel's
 * neighbours already differ, and leaves the layer's outermost pixels as they are.
 */
fun sharpeningEffect(strength: Float): RenderEffect? {
    if (strength <= 0f) return null
    val program = runtimeShaderProgram(RCAS_SOURCE) ?: return null
    program.setFloat("strength", strength.coerceAtMost(1f) * STRONGEST_OVER_RCAS)
    return program.effect("content")
}

// RCAS at AMD's limit only shows on a page enlarged several times; past it, edges ring a little but the change shows at
// reading size
private const val STRONGEST_OVER_RCAS = 2f

private val RCAS_SOURCE = """
    // FidelityFX Super Resolution 1.0 RCAS, ported from AMD's ffx_fsr1.h
    //
    // Copyright (c) 2021 Advanced Micro Devices, Inc. All rights reserved.
    // Permission is hereby granted, free of charge, to any person obtaining a copy
    // of this software and associated documentation files(the "Software"), to deal
    // in the Software without restriction, including without limitation the rights
    // to use, copy, modify, merge, publish, distribute, sublicense, and / or sell
    // copies of the Software, and to permit persons to whom the Software is
    // furnished to do so, subject to the following conditions :
    // The above copyright notice and this permission notice shall be included in
    // all copies or substantial portions of the Software.
    // THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
    // IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
    // FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT.IN NO EVENT SHALL THE
    // AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
    // LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
    // OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
    // THE SOFTWARE.

    uniform shader content;
    uniform float strength;

    half4 main(float2 p) {
        float4 b = content.eval(p + float2(0, -1));
        float4 d = content.eval(p + float2(-1, 0));
        float4 e = content.eval(p);
        float4 f = content.eval(p + float2(1, 0));
        float4 h = content.eval(p + float2(0, 1));
        float3 mn4 = min(min(b.rgb, d.rgb), min(f.rgb, h.rgb));
        float3 mx4 = max(max(b.rgb, d.rgb), max(f.rgb, h.rgb));
        float3 hitMin = min(mn4, e.rgb) / (4.0 * mx4 + 0.00001);
        float3 hitMax = (1.0 - max(mx4, e.rgb)) / (4.0 * mn4 - 4.0 - 0.00001);
        float3 lobeRGB = max(-hitMin, hitMax);
        float lobe = max(-0.1875, min(max(max(lobeRGB.r, lobeRGB.g), lobeRGB.b), 0.0));
        float3 c = (lobe * (b.rgb + d.rgb + f.rgb + h.rgb) + e.rgb) / (4.0 * lobe + 1.0);
        // Katari: strength scales the change linearly and may exceed 1, so the result is clamped to the pixel's alpha
        return half4(clamp(mix(e.rgb, c, strength), 0.0, e.a), e.a);
    }
""".trimIndent()
