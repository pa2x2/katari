package app.katari.model.builder.architectures.upscaler.esrgan

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.architectures.CheckpointWeights
import app.katari.model.builder.architectures.upscaler.UpscalerArchitecture
import app.katari.model.builder.architectures.upscaler.UpscalerFormat
import app.katari.model.builder.architectures.upscaler.UpscalerOutput
import app.katari.model.builder.graph.BinaryOperation
import app.katari.model.builder.graph.NcnnGraph
import app.katari.model.builder.graph.binary
import app.katari.model.builder.graph.concat
import app.katari.model.builder.graph.convolution
import app.katari.model.builder.graph.leakyRelu
import app.katari.model.builder.graph.nearestUpscale
import app.katari.model.builder.graph.pixelUnshuffle
import app.katari.model.builder.graph.scalar
import kotlin.math.sqrt

/**
 * ESRGAN's RRDBNet: residual-in-residual dense blocks, then ×2 nearest upsampling steps, each followed by a
 * convolution. Real-ESRGAN's ×2 and ×1 nets first fold each 2×2 or 4×4 patch of pixels into channels.
 */
internal object EsrganArchitecture : UpscalerArchitecture {
    override val name = "ESRGAN"

    override fun matches(weights: CheckpointWeights): Boolean = EsrganNaming.of(weights.names) != null

    override fun build(graph: NcnnGraph, weights: CheckpointWeights, image: String): UpscalerOutput {
        val naming = EsrganNaming.of(weights.names) ?: throw UnsupportedModelException("an ESRGAN without its naming")
        val blocks = generateSequence(0) { it + 1 }.takeWhile { "${naming.dense(it, 1, 1)}.weight" in weights }.count()
        val upscales =
            generateSequence(1) { it + 1 }.takeWhile { "${naming.upscale(it)}.weight" in weights }.count()
        val net = EsrganNet(graph, weights, naming)
        val firstWeight = weights["${naming.first}.weight"]
        val netInputChannels = firstWeight.shape[1]
        val outputChannels = weights["${naming.last(upscales)}.weight"].shape[0]
        val unshuffle = unshuffleFactor(netInputChannels, outputChannels)

        val unshuffled = if (unshuffle > 1) graph.pixelUnshuffle(image, unshuffle) else image
        val features = net.convolution(unshuffled, naming.first)
        var trunk = features
        repeat(blocks) { block -> trunk = net.residualInResidual(trunk, block) }
        var x = graph.binary(features, net.convolution(trunk, naming.trunk(blocks)), BinaryOperation.Add)
        for (step in 1..upscales) {
            x = graph.leakyRelu(net.convolution(graph.nearestUpscale(x, 2), naming.upscale(step)), SLOPE)
        }
        x = graph.leakyRelu(net.convolution(x, naming.highResolution(upscales)), SLOPE)
        val format = UpscalerFormat(
            scale = (1 shl upscales) / unshuffle,
            inputChannels = netInputChannels / (unshuffle * unshuffle),
            outputChannels = outputChannels,
            sideMultiple = unshuffle,
            border = 0,
        )
        return UpscalerOutput(net.convolution(x, naming.last(upscales)), format)
    }

    /** Real-ESRGAN's ×2 and ×1 nets read 4 or 16 times the channels they write; Spandrel tells them so too. */
    private fun unshuffleFactor(inputChannels: Int, outputChannels: Int): Int {
        if (inputChannels != outputChannels * 4 && inputChannels != outputChannels * 16) return 1
        return sqrt((inputChannels / outputChannels).toDouble()).toInt()
    }
}

private const val SLOPE = 0.2f
private const val RESIDUAL_SCALE = 0.2f
private const val DENSE_CONVOLUTIONS = 5
private const val DENSE_BLOCKS = 3

private class EsrganNet(val graph: NcnnGraph, val weights: CheckpointWeights, val naming: EsrganNaming) {
    fun convolution(x: String, name: String): String =
        graph.convolution(x, weights["$name.weight"], weights["$name.bias"])

    fun residualInResidual(x: String, block: Int): String {
        var y = x
        for (denseBlock in 1..DENSE_BLOCKS) y = denseBlock(y, block, denseBlock)
        return scaledResidual(y, x)
    }

    /** Each convolution reads the block's input and every earlier convolution's output. */
    private fun denseBlock(x: String, block: Int, denseBlock: Int): String {
        val shortcut = naming.shortcut(block, denseBlock)?.takeIf { "$it.weight" in weights }
        val outputs = mutableListOf(x)
        for (index in 1 until DENSE_CONVOLUTIONS) {
            var y = graph.leakyRelu(convolution(joined(outputs), naming.dense(block, denseBlock, index)), SLOPE)
            if (shortcut != null && index == 2) {
                y = graph.binary(y, graph.convolution(x, weights["$shortcut.weight"], null), BinaryOperation.Add)
            }
            if (shortcut != null && index == 4) y = graph.binary(y, outputs[2], BinaryOperation.Add)
            outputs += y
        }
        return scaledResidual(convolution(joined(outputs), naming.dense(block, denseBlock, DENSE_CONVOLUTIONS)), x)
    }

    private fun joined(blobs: List<String>): String = blobs.singleOrNull() ?: graph.concat(blobs)

    private fun scaledResidual(y: String, x: String): String =
        graph.binary(graph.scalar(y, BinaryOperation.Multiply, RESIDUAL_SCALE), x, BinaryOperation.Add)
}
