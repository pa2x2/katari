package app.katari.model.builder.architectures.upscaler

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.architectures.CheckpointWeights
import app.katari.model.builder.architectures.upscaler.compact.CompactArchitecture
import app.katari.model.builder.architectures.upscaler.esrgan.EsrganArchitecture
import app.katari.model.builder.architectures.upscaler.span.SpanArchitecture
import app.katari.model.builder.formats.readCheckpoint
import app.katari.model.builder.graph.NcnnGraph
import app.katari.model.builder.graph.write
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import kotlin.math.sqrt

/** An upscaler built from a checkpoint: what it reads and writes, and the name of its architecture. */
class BuiltUpscaler(val format: UpscalerFormat, val architecture: String)

/** An upscaler architecture, told from the others by the names of its checkpoint's tensors as Spandrel tells them. */
internal interface UpscalerArchitecture {
    /** As the model's authors and OpenModelDB name it. */
    val name: String

    fun matches(weights: CheckpointWeights): Boolean

    fun build(graph: NcnnGraph, weights: CheckpointWeights, image: String): UpscalerOutput
}

internal class UpscalerOutput(val blob: String, val format: UpscalerFormat)

private val architectures = listOf(EsrganArchitecture, CompactArchitecture, SpanArchitecture)

/**
 * Builds the ESRGAN, Compact or SPAN upscaler in [checkpoint], told apart by its tensors, and writes [UpscalerFiles]
 * to [output], the weights in half precision. Throws [UpscalerBuildException] when it can't, and [IOException] when
 * the files can't be written.
 */
fun buildCheckpointUpscaler(checkpoint: File, output: (name: String) -> File): BuiltUpscaler {
    val tensors = try {
        readCheckpoint(checkpoint)
    } catch (error: UnsupportedModelException) {
        throw UpscalerBuildException.Unreadable(error)
    } catch (error: IOException) {
        // A file that only starts like a checkpoint breaks the readers anywhere in it, as a broken zip or otherwise
        throw UpscalerBuildException.Unreadable(error)
    } catch (error: RuntimeException) {
        throw UpscalerBuildException.Unreadable(error)
    }
    val weights = CheckpointWeights(tensors)
    val architecture = architectures.firstOrNull { it.matches(weights) }
        ?: throw UpscalerBuildException.UnknownArchitecture()
    val graph = NcnnGraph()
    graph.input(UpscalerBlobs.IMAGE)
    val built = try {
        architecture.build(graph, weights, UpscalerBlobs.IMAGE)
    } catch (error: UnsupportedModelException) {
        throw UpscalerBuildException.Unbuildable(error)
    }
    graph.layers.single { built.blob in it.outputs }.outputs = listOf(UpscalerBlobs.UPSCALED)
    graph.write(output(UpscalerFiles.GRAPH), output(UpscalerFiles.WEIGHTS), halfPrecision = true)
    output(UpscalerFiles.FORMAT).writeText(Json.encodeToString(built.format))
    return BuiltUpscaler(built.format, architecture.name)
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
