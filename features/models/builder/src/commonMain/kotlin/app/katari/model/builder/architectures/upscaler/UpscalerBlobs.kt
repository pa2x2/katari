package app.katari.model.builder.architectures.upscaler

/**
 * A built upscaler reads [IMAGE], the image's channels in [0, 1], and writes [UPSCALED], the image
 * [UpscalerFormat.scale] times as wide and high, in about the same range but not clamped to it.
 */
object UpscalerBlobs {
    const val IMAGE = "in0"
    const val UPSCALED = "out0"
}
