package app.katari.core.image.draw

/**
 * FSR's shader bodies are written once in SkSL's types and run both as SkSL, for images, and as GLSL in a video
 * player's user shader, for video. Each wraps the body with its own way of reading pixels and its own entry point.
 */
internal val FSR_LICENCE = """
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
""".trimIndent()

/** A shader of FSR's [part] with AMD's notice, made of [parts] in order. */
internal fun fsrShader(part: String, vararg parts: String): String =
    (listOf("// FidelityFX Super Resolution 1.0 $part, ported from AMD's ffx_fsr1.h", FSR_LICENCE) + parts)
        .joinToString("\n\n")

/** [sksl], whose types are the only part GLSL spells differently, in GLSL. */
internal fun glsl(sksl: String): String = sksl
    .replace(Regex("""\bfloat([234])\b"""), "vec$1")
    .replace(Regex("""\bhalf4\b"""), "vec4")
