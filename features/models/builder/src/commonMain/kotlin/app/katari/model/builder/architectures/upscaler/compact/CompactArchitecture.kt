package app.katari.model.builder.architectures.upscaler.compact

import app.katari.model.builder.architectures.CheckpointWeights
import app.katari.model.builder.architectures.upscaler.UpscalerArchitecture
import app.katari.model.builder.architectures.upscaler.UpscalerFormat
import app.katari.model.builder.architectures.upscaler.UpscalerOutput
import app.katari.model.builder.architectures.upscaler.shuffledChannels
import app.katari.model.builder.graph.BinaryOperation
import app.katari.model.builder.graph.NcnnGraph
import app.katari.model.builder.graph.binary
import app.katari.model.builder.graph.convolution
import app.katari.model.builder.graph.nearestUpscale
import app.katari.model.builder.graph.pixelShuffle
import app.katari.model.builder.graph.prelu

/**
 * Real-ESRGAN's SRVGGNetCompact: `body` alternates 3×3 convolutions and PReLUs, the last convolution's channels are
 * pixel-shuffled up, and the input, upscaled by nearest neighbour, is added to the result.
 */
internal object CompactArchitecture : UpscalerArchitecture {
    override val name = "Compact"

    override fun matches(weights: CheckpointWeights): Boolean = "body.0.weight" in weights && "body.1.weight" in weights

    override fun build(graph: NcnnGraph, weights: CheckpointWeights, image: String): UpscalerOutput {
        val last = generateSequence(0) { it + 1 }.takeWhile { "body.$it.weight" in weights }.last()
        val inputChannels = weights["body.0.weight"].shape[1]
        val shuffled = shuffledChannels(weights["body.$last.bias"].shape[0], inputChannels)
        var x = image
        for (index in 0..last) {
            x = if (index % 2 == 0) {
                graph.convolution(x, weights["body.$index.weight"], weights["body.$index.bias"])
            } else {
                graph.prelu(x, weights["body.$index.weight"])
            }
        }
        val scale = shuffled.scale
        val upscaled = if (scale > 1) graph.pixelShuffle(x, scale) else x
        val base = if (scale > 1) graph.nearestUpscale(image, scale) else image
        return UpscalerOutput(
            graph.binary(upscaled, base, BinaryOperation.Add),
            UpscalerFormat(scale, inputChannels, shuffled.channels, sideMultiple = 1, border = 0),
        )
    }
}
