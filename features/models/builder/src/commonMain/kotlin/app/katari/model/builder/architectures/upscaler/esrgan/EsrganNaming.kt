package app.katari.model.builder.architectures.upscaler.esrgan

/**
 * Where an ESRGAN checkpoint keeps each convolution. Three generations name the same net differently; [upscales] is
 * how many ×2 steps the net takes and [blocks] how many residual-in-residual dense blocks it has.
 */
internal sealed interface EsrganNaming {
    val first: String

    fun dense(block: Int, denseBlock: Int, convolution: Int): String

    fun trunk(blocks: Int): String

    fun upscale(step: Int): String

    fun highResolution(upscales: Int): String

    fun last(upscales: Int): String

    /** ESRGAN+'s extra 1×1 convolution of a dense block's input, which only original-naming checkpoints carry. */
    fun shortcut(block: Int, denseBlock: Int): String? = null

    /** The original ESRGAN's flattened `nn.Sequential`, as ESRGAN+ and most community models keep it. */
    object Original : EsrganNaming {
        override val first = "model.0"

        override fun dense(block: Int, denseBlock: Int, convolution: Int) =
            "model.1.sub.$block.RDB$denseBlock.conv$convolution.0"

        override fun trunk(blocks: Int) = "model.1.sub.$blocks"

        // Each ×2 step is an upsample, a convolution and an activation, so its convolution is every third module.
        override fun upscale(step: Int) = "model.${step * 3}"

        override fun highResolution(upscales: Int) = "model.${upscales * 3 + 2}"

        override fun last(upscales: Int) = "model.${upscales * 3 + 4}"

        override fun shortcut(block: Int, denseBlock: Int) = "model.1.sub.$block.RDB$denseBlock.conv1x1"
    }

    /** BasicSR's `RRDBNet`, as Real-ESRGAN publishes it. */
    object RealEsrgan : EsrganNaming {
        override val first = "conv_first"

        override fun dense(block: Int, denseBlock: Int, convolution: Int) =
            "body.$block.rdb$denseBlock.conv$convolution"

        override fun trunk(blocks: Int) = "conv_body"

        override fun upscale(step: Int) = "conv_up$step"

        override fun highResolution(upscales: Int) = "conv_hr"

        override fun last(upscales: Int) = "conv_last"
    }

    /** The ESRGAN repository's later naming, which BSRGAN and RealSR kept. */
    object Bsrgan : EsrganNaming {
        override val first = "conv_first"

        override fun dense(block: Int, denseBlock: Int, convolution: Int) =
            "RRDB_trunk.$block.RDB$denseBlock.conv$convolution"

        override fun trunk(blocks: Int) = "trunk_conv"

        override fun upscale(step: Int) = "upconv$step"

        override fun highResolution(upscales: Int) = "HRconv"

        override fun last(upscales: Int) = "conv_last"
    }

    companion object {
        fun of(names: Set<String>): EsrganNaming? = listOf(Original, RealEsrgan, Bsrgan).firstOrNull {
            "${it.first}.weight" in names && "${it.dense(0, 1, 1)}.weight" in names
        }
    }
}
