package app.katari.image.enhancement.provider.ondevice.user

import app.katari.model.builder.architectures.upscaler.UpscalerBlobs
import app.katari.model.builder.architectures.upscaler.UpscalerFormat
import app.katari.model.engine.ncnn.NcnnModel
import app.katari.model.engine.ncnn.NcnnNet

/**
 * What a ready ncnn upscaler reads and writes, which only shows by running it: on two square inputs, an output side of
 * (side − 2 × border) × scale tells both apart. Inputs stay multiples of [SIDE_MULTIPLE], which suits nets that fold
 * pixels into channels and costs the others nothing. Null when the net doesn't run or answers no upscaler would.
 */
internal fun probeNcnnUpscaler(model: NcnnModel): UpscalerFormat? {
    val (small, large) = NcnnNet.load(model, threads = 1, gpu = null).use { net ->
        listOf(SMALL, LARGE).map { side -> net.outputShape(side) ?: return null }
    }
    val channels = small[0]
    if (large[0] != channels || small[1] != small[2] || large[1] != large[2]) return null
    val growth = large[1] - small[1]
    if (growth <= 0 || growth % (LARGE - SMALL) != 0) return null
    val scale = growth / (LARGE - SMALL)
    val lost = SMALL * scale - small[1]
    if (lost < 0 || lost % (2 * scale) != 0) return null
    return UpscalerFormat(
        scale = scale,
        inputChannels = 3,
        outputChannels = channels,
        sideMultiple = SIDE_MULTIPLE,
        border = lost / (2 * scale),
    )
}

/** Channels, height and width the net writes for a grey [side] by [side] image; null when it fails. */
private fun NcnnNet.outputShape(side: Int): IntArray? = runCatching {
    extract { extractor ->
        extractor.input(UpscalerBlobs.IMAGE, FloatArray(3 * side * side) { 0.5f }, intArrayOf(3, side, side))
        extractor.extract(UpscalerBlobs.UPSCALED).use { it.shape }
    }
}.getOrNull()?.takeIf { it.size == 3 }

private const val SMALL = 64
private const val LARGE = 96
private const val SIDE_MULTIPLE = 8
