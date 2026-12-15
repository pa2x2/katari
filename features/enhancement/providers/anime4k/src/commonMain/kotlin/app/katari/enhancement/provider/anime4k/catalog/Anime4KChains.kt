package app.katari.enhancement.provider.anime4k.catalog

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/** Anime4K's modes; the doubled ones restore twice, which suits a picture shown at [madeForScale] or more. */
internal enum class Anime4KMode(
    val id: String,
    val label: StringResource,
    val description: StringResource,
    val madeForScale: Float = 1f,
    /** For a doubled mode, the mode it runs before restoring a second time. */
    val single: Anime4KMode? = null,
) {
    A("a", MR.strings.anime4k_mode_a, MR.strings.anime4k_mode_a_description),
    B("b", MR.strings.anime4k_mode_b, MR.strings.anime4k_mode_b_description),
    C("c", MR.strings.anime4k_mode_c, MR.strings.anime4k_mode_c_description),
    AA("aa", MR.strings.anime4k_mode_aa, MR.strings.anime4k_mode_aa_description, madeForScale = 2f, single = A),
    BB("bb", MR.strings.anime4k_mode_bb, MR.strings.anime4k_mode_bb_description, madeForScale = 2f, single = B),
    CA("ca", MR.strings.anime4k_mode_ca, MR.strings.anime4k_mode_ca_description, madeForScale = 2f, single = C),
}

/** The sizes of Anime4K's networks, in its own letters, from the lightest. */
internal enum class Anime4KStrength(val letter: String, val label: StringResource, val description: StringResource?) {
    S("S", MR.strings.anime4k_strength_small, MR.strings.anime4k_strength_small_description),
    M("M", MR.strings.anime4k_strength_medium, MR.strings.anime4k_strength_medium_description),
    L("L", MR.strings.anime4k_strength_large, null),
    VL("VL", MR.strings.anime4k_strength_very_large, null),
    UL("UL", MR.strings.anime4k_strength_ultra_large, MR.strings.anime4k_strength_ultra_large_description),
    ;

    /** The strength Anime4K's own templates run after the first doubling: two sizes smaller, and Small at least. */
    val second: Anime4KStrength get() = entries[maxOf(ordinal - 2, 0)]

    val smaller: Anime4KStrength? get() = entries.getOrNull(ordinal - 1)
}

/**
 * The shader files [mode] at [strength] runs, in order, as Anime4K's own mpv templates chain them: lines restored or
 * the noise removed, doubled, shrunk back when that overshoots the screen, and doubled again.
 */
internal fun anime4KChain(mode: Anime4KMode, strength: Anime4KStrength): List<String> {
    val x = strength.letter
    val y = strength.second.letter
    val downscale = listOf("Anime4K_AutoDownscalePre_x2.glsl", "Anime4K_AutoDownscalePre_x4.glsl")
    val last = "Anime4K_Upscale_CNN_x2_$y.glsl"
    val chain = when (mode) {
        Anime4KMode.A -> listOf("Anime4K_Restore_CNN_$x.glsl", "Anime4K_Upscale_CNN_x2_$x.glsl") + downscale
        Anime4KMode.B -> listOf("Anime4K_Restore_CNN_Soft_$x.glsl", "Anime4K_Upscale_CNN_x2_$x.glsl") + downscale
        Anime4KMode.C -> listOf("Anime4K_Upscale_Denoise_CNN_x2_$x.glsl") + downscale
        Anime4KMode.AA -> listOf(
            "Anime4K_Restore_CNN_$x.glsl",
            "Anime4K_Upscale_CNN_x2_$x.glsl",
            "Anime4K_Restore_CNN_$y.glsl",
        ) + downscale
        Anime4KMode.BB -> listOf("Anime4K_Restore_CNN_Soft_$x.glsl", "Anime4K_Upscale_CNN_x2_$x.glsl") + downscale +
            "Anime4K_Restore_CNN_Soft_$y.glsl"
        Anime4KMode.CA -> listOf("Anime4K_Upscale_Denoise_CNN_x2_$x.glsl") + downscale + "Anime4K_Restore_CNN_$y.glsl"
    }
    return listOf("Anime4K_Clamp_Highlights.glsl") + chain + last
}
