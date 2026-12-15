package app.katari.core.image.draw

/**
 * FidelityFX Super Resolution 1.0 EASU, ported from AMD's ffx_fsr1.h: `easu(pp)` gives the output pixel whose centre
 * lies at `pp + 0.5` in input pixels, reading input pixels through `texel(index)`, which each wrapper defines.
 */
private val EASU_BODY = """
float luma(float4 c) {
    return c.b * 0.5 + (c.r * 0.5 + c.g);
}

// One of the four bilinear corners' contribution to the edge direction and length, from the '+' around it:
// a above, b left, c the corner, d right, e below
void edge(inout float2 dir, inout float len, float w, float a, float b, float c, float d, float e) {
    float dc = d - c;
    float cb = c - b;
    float lenX = max(abs(dc), abs(cb));
    lenX = lenX > 0.0 ? 1.0 / lenX : 0.0;
    float dirX = d - b;
    dir.x += dirX * w;
    lenX = clamp(abs(dirX) * lenX, 0.0, 1.0);
    len += lenX * lenX * w;
    float ec = e - c;
    float ca = c - a;
    float lenY = max(abs(ec), abs(ca));
    lenY = lenY > 0.0 ? 1.0 / lenY : 0.0;
    float dirY = e - a;
    dir.y += dirY * w;
    lenY = clamp(abs(dirY) * lenY, 0.0, 1.0);
    len += lenY * lenY * w;
}

void tap(inout float4 sum, inout float weights, float2 off, float2 dir, float2 len, float lob, float clp, float4 c) {
    float2 v = float2(off.x * dir.x + off.y * dir.y, off.x * -dir.y + off.y * dir.x) * len;
    float d2 = min(dot(v, v), clp);
    float wB = 0.4 * d2 - 1.0;
    float wA = lob * d2 - 1.0;
    wB *= wB;
    wA *= wA;
    wB = 1.5625 * wB - 0.5625;
    float w = wB * wA;
    sum += c * w;
    weights += w;
}

float4 easu(float2 pp) {
    float2 fp = floor(pp);
    pp -= fp;
    //    b c
    //  e f g h
    //  i j k l
    //    n o
    float4 bC = texel(fp + float2(0, -1));
    float4 cC = texel(fp + float2(1, -1));
    float4 eC = texel(fp + float2(-1, 0));
    float4 fC = texel(fp);
    float4 gC = texel(fp + float2(1, 0));
    float4 hC = texel(fp + float2(2, 0));
    float4 iC = texel(fp + float2(-1, 1));
    float4 jC = texel(fp + float2(0, 1));
    float4 kC = texel(fp + float2(1, 1));
    float4 lC = texel(fp + float2(2, 1));
    float4 nC = texel(fp + float2(0, 2));
    float4 oC = texel(fp + float2(1, 2));
    float bL = luma(bC), cL = luma(cC), eL = luma(eC), fL = luma(fC), gL = luma(gC), hL = luma(hC);
    float iL = luma(iC), jL = luma(jC), kL = luma(kC), lL = luma(lC), nL = luma(nC), oL = luma(oC);

    float2 dir = float2(0);
    float len = 0.0;
    edge(dir, len, (1.0 - pp.x) * (1.0 - pp.y), bL, eL, fL, gL, jL);
    edge(dir, len, pp.x * (1.0 - pp.y), cL, fL, gL, hL, kL);
    edge(dir, len, (1.0 - pp.x) * pp.y, fL, iL, jL, kL, nL);
    edge(dir, len, pp.x * pp.y, gL, jL, kL, lL, oL);

    float dirR = dot(dir, dir);
    bool zero = dirR < 1.0 / 32768.0;
    dirR = zero ? 1.0 : inversesqrt(dirR);
    dir.x = zero ? 1.0 : dir.x;
    dir *= dirR;
    len = len * 0.5;
    len *= len;
    float stretch = dot(dir, dir) / max(abs(dir.x), abs(dir.y));
    float2 len2 = float2(1.0 + (stretch - 1.0) * len, 1.0 - 0.5 * len);
    float lob = 0.5 + (0.25 - 0.04 - 0.5) * len;
    float clp = 1.0 / lob;

    float4 sum = float4(0);
    float weights = 0.0;
    tap(sum, weights, float2(0, -1) - pp, dir, len2, lob, clp, bC);
    tap(sum, weights, float2(1, -1) - pp, dir, len2, lob, clp, cC);
    tap(sum, weights, float2(-1, 1) - pp, dir, len2, lob, clp, iC);
    tap(sum, weights, float2(0, 1) - pp, dir, len2, lob, clp, jC);
    tap(sum, weights, float2(0, 0) - pp, dir, len2, lob, clp, fC);
    tap(sum, weights, float2(-1, 0) - pp, dir, len2, lob, clp, eC);
    tap(sum, weights, float2(1, 1) - pp, dir, len2, lob, clp, kC);
    tap(sum, weights, float2(2, 1) - pp, dir, len2, lob, clp, lC);
    tap(sum, weights, float2(2, 0) - pp, dir, len2, lob, clp, hC);
    tap(sum, weights, float2(1, 0) - pp, dir, len2, lob, clp, gC);
    tap(sum, weights, float2(1, 2) - pp, dir, len2, lob, clp, oC);
    tap(sum, weights, float2(0, 2) - pp, dir, len2, lob, clp, nC);
    float4 lo = min(min(fC, gC), min(jC, kC));
    float4 hi = max(max(fC, gC), max(jC, kC));
    return clamp(sum / weights, lo, hi);
}
""".trimIndent()

internal val FSR_EASU_SOURCE = fsrShader(
    "EASU",
    """
    uniform shader image;
    uniform float2 origin;
    uniform float2 texelsPerUnit;

    float4 texel(float2 index) {
        return image.eval(index + 0.5);
    }
    """.trimIndent(),
    EASU_BODY,
    """
    half4 main(float2 p) {
        return half4(easu((p - origin) * texelsPerUnit - 0.5));
    }
    """.trimIndent(),
)

/**
 * FSR 1's upscaling as a video player's user shader: it scales the video's picture up to the size it is shown at, and
 * does nothing when the picture is already as large.
 */
internal val FSR_EASU_VIDEO_SHADER = fsrShader(
    "EASU",
    """
    //!HOOK MAIN
    //!BIND HOOKED
    //!DESC FSR 1 EASU
    //!WIDTH OUTPUT.w
    //!HEIGHT OUTPUT.h
    //!WHEN OUTPUT.w OUTPUT.h * MAIN.w MAIN.h * / 1.0 >

    vec4 texel(vec2 index) {
        return HOOKED_tex((index + 0.5) * HOOKED_pt);
    }
    """.trimIndent(),
    glsl(EASU_BODY),
    """
    vec4 hook() {
        return easu(HOOKED_pos * HOOKED_size - 0.5);
    }
    """.trimIndent(),
)
