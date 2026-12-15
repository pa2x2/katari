package app.katari.model.builder.architectures.upscaler.span

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.architectures.CheckpointWeights
import app.katari.model.builder.architectures.upscaler.UpscalerArchitecture
import app.katari.model.builder.architectures.upscaler.UpscalerFormat
import app.katari.model.builder.architectures.upscaler.UpscalerOutput
import app.katari.model.builder.architectures.upscaler.shuffledChannels
import app.katari.model.builder.graph.BinaryOperation
import app.katari.model.builder.graph.NcnnGraph
import app.katari.model.builder.graph.activation
import app.katari.model.builder.graph.binary
import app.katari.model.builder.graph.concat
import app.katari.model.builder.graph.convolution
import app.katari.model.builder.graph.pixelShuffle
import app.katari.model.builder.graph.scalar
import app.katari.model.builder.tensor.Tensor

/**
 * SPAN: six parameter-free attention blocks over folded 3×3 convolutions, their features joined, then pixel-shuffled
 * up. Unless the checkpoint carries `no_norm`, the input is first centred on DIV2K's mean and scaled to 0–255, while
 * the output stays in 0–1.
 */
internal object SpanArchitecture : UpscalerArchitecture {
    override val name = "SPAN"

    override fun matches(weights: CheckpointWeights): Boolean =
        listOf(
            "conv_1.sk.weight",
            "block_1.c1_r.sk.weight",
            "conv_cat.weight",
            "conv_2.sk.weight",
            "upsampler.0.weight",
        )
            .all { it in weights }

    override fun build(graph: NcnnGraph, weights: CheckpointWeights, image: String): UpscalerOutput {
        val inputChannels = weights["conv_1.sk.weight"].shape[1]
        val shuffled = shuffledChannels(weights["upsampler.0.weight"].shape[0], inputChannels)
        val net = SpanNet(graph, weights)
        val normalized = if ("no_norm" in weights) image else net.normalized(image, inputChannels)
        val features = net.branches(normalized, "conv_1")
        val first = net.attentionBlock(features, "block_1")
        var last = first
        for (block in 2..BLOCKS) last = net.attentionBlock(last.output, "block_$block")
        val refined = net.branches(last.output, "conv_2")
        val joined = graph.concat(listOf(features, refined, first.output, last.firstActivated))
        val mixed = graph.convolution(joined, weights["conv_cat.weight"], weights["conv_cat.bias"])
        val shuffle = graph.convolution(mixed, weights["upsampler.0.weight"], weights["upsampler.0.bias"])
        return UpscalerOutput(
            if (shuffled.scale > 1) graph.pixelShuffle(shuffle, shuffled.scale) else shuffle,
            UpscalerFormat(shuffled.scale, inputChannels, shuffled.channels, sideMultiple = 1, border = 0),
        )
    }
}

private const val BLOCKS = 6
private const val IMAGE_RANGE = 255f
private val DIV2K_MEAN = floatArrayOf(0.4488f, 0.4371f, 0.4040f)

/**
 * [firstActivated] is the block's first convolution after its SiLU: SPAN applies that SiLU in place, so the tensor the
 * block hands on, and the trained weights after it expect, is the activated one.
 */
private class AttentionBlock(val output: String, val firstActivated: String)

private class SpanNet(val graph: NcnnGraph, val weights: CheckpointWeights) {
    fun normalized(image: String, channels: Int): String {
        if (channels != DIV2K_MEAN.size) throw UnsupportedModelException("a normalized SPAN of $channels channels")
        val mean = graph.memory(Tensor.of(listOf(channels, 1, 1), DIV2K_MEAN))
        return graph.scalar(graph.binary(image, mean, BinaryOperation.Subtract), BinaryOperation.Multiply, IMAGE_RANGE)
    }

    fun branches(x: String, name: String): String {
        val folded = weights.foldedBranches(name)
        return graph.convolution(x, folded.weight, folded.bias)
    }

    /** The block's last convolution, through a sigmoid centred on 0, weighs the sum of itself and the block's input. */
    fun attentionBlock(x: String, name: String): AttentionBlock {
        val first = activation(branches(x, "$name.c1_r"))
        val second = branches(first, "$name.c2_r")
        val third = branches(activation(second), "$name.c3_r")
        val attention = graph.scalar(graph.activation(third, "sigmoid"), BinaryOperation.Subtract, ATTENTION_CENTRE)
        val output = graph.binary(graph.binary(third, x, BinaryOperation.Add), attention, BinaryOperation.Multiply)
        return AttentionBlock(output, first)
    }

    private fun activation(x: String): String = graph.activation(x, "silu")
}

private const val ATTENTION_CENTRE = 0.5f
