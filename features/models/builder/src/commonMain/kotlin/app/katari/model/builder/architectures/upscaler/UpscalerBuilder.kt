package app.katari.model.builder.architectures.upscaler

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.architectures.CheckpointWeights
import app.katari.model.builder.architectures.upscaler.compact.CompactArchitecture
import app.katari.model.builder.architectures.upscaler.esrgan.EsrganArchitecture
import app.katari.model.builder.architectures.upscaler.span.SpanArchitecture
import app.katari.model.builder.formats.readCheckpoint
import app.katari.model.builder.graph.NcnnGraph
import java.io.File
import kotlin.math.sqrt

internal class Upscaler(val graph: NcnnGraph, val format: UpscalerFormat)

internal class UpscalerOutput(val blob: String, val format: UpscalerFormat)

/** An upscaler architecture, told from the others by the names of its checkpoint's tensors as Spandrel tells them. */
internal interface UpscalerArchitecture {
    fun matches(weights: CheckpointWeights): Boolean

    fun build(graph: NcnnGraph, weights: CheckpointWeights, image: String): UpscalerOutput
}

private val architectures = listOf(EsrganArchitecture, CompactArchitecture, SpanArchitecture)

internal fun buildUpscaler(checkpoint: File): Upscaler {
    val weights = CheckpointWeights(readCheckpoint(checkpoint))
    val architecture = architectures.firstOrNull { it.matches(weights) }
        ?: throw UnsupportedModelException("an upscaler of none of the known architectures")
    val graph = NcnnGraph()
    graph.input(UpscalerBlobs.IMAGE)
    val output = architecture.build(graph, weights, UpscalerBlobs.IMAGE)
    graph.layers.single { output.blob in it.outputs }.outputs = listOf(UpscalerBlobs.UPSCALED)
    return Upscaler(graph, output.format)
}

internal class ShuffledChannels(val scale: Int, val channels: Int)

/**
 * The scale and channels behind [shuffled] channels that a pixel shuffle spreads out, trying [inputChannels] first,
 * then the usual image channel counts: the weights alone can't tell 12 channels apart as 3 at ×2 from 12 at ×1.
 */
internal fun shuffledChannels(shuffled: Int, inputChannels: Int): ShuffledChannels {
    for (channels in listOf(inputChannels, 3, 4, 1)) {
        if (shuffled % channels != 0) continue
        val scale = sqrt((shuffled / channels).toDouble()).toInt()
        if (scale * scale * channels == shuffled) return ShuffledChannels(scale, channels)
    }
    throw UnsupportedModelException("$shuffled channels before a pixel shuffle")
}
