package app.katari.model.builder.architectures.upscaler

import kotlinx.serialization.Serializable

/** What an upscaler reads and writes, stored beside it because an imported checkpoint only shows it once read. */
@Serializable
data class UpscalerFormat(
    val scale: Int,
    val inputChannels: Int,
    val outputChannels: Int,
    /** The input's width and height must be multiples of it, for nets that start by folding pixels into channels. */
    val sideMultiple: Int,
    /** Input pixels on each side the net reads without writing output for them, so tiles must overlap by twice that. */
    val border: Int,
)
