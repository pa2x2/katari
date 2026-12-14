package app.katari.model.builder.preparation

import app.katari.model.artifacts.api.descriptor.ModelArtifactPreparation
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.architectures.upscaler.UpscalerBlobs
import app.katari.model.builder.architectures.upscaler.UpscalerFiles
import app.katari.model.builder.architectures.upscaler.UpscalerFormat
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Takes waifu2x-ncnn-vulkan's ready ×2 CUNet files as they are, renaming their input and output blobs to
 * [UpscalerBlobs]'s.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class Waifu2xCunetPreparer : ModelArtifactPreparer {
    override val id: String = ID
    override val revision: Int = 1

    override fun prepare(download: (name: String) -> File, output: (name: String) -> File) {
        output(UpscalerFiles.GRAPH).writeText(withUpscalerBlobs(download(GRAPH).readText()))
        download(WEIGHTS).copyTo(output(UpscalerFiles.WEIGHTS), overwrite = true)
        output(UpscalerFiles.FORMAT).writeText(Json.encodeToString(FORMAT))
    }

    companion object {
        const val GRAPH = "cunet.param"
        const val WEIGHTS = "cunet.bin"
        private const val ID = "waifu2x-cunet-x2"

        // waifu2x-ncnn-vulkan pads each tile by 18 pixels for CUNet; odd sides lose their last pixel.
        private val FORMAT =
            UpscalerFormat(scale = 2, inputChannels = 3, outputChannels = 3, sideMultiple = 2, border = 18)

        val preparation = ModelArtifactPreparation(ID, UpscalerFiles.all)
    }
}

private fun withUpscalerBlobs(param: String): String {
    val lines = param.lines().filter(String::isNotBlank)
    val layers = lines.drop(2).map { it.trim().split(Regex("\\s+")) }
    val bottoms = layers.flatMap { it.blobs().take(it[2].toInt()) }.toSet()
    val tops = layers.flatMap { it.blobs().drop(it[2].toInt()) }
    val input = layers.filter { it[0] == "Input" }.flatMap { it.blobs() }.singleOrNull()
        ?: throw UnsupportedModelException("waifu2x graph without a single input")
    val output = tops.filterNot { it in bottoms }.singleOrNull()
        ?: throw UnsupportedModelException("waifu2x graph without a single output")
    val renamed = mapOf(input to UpscalerBlobs.IMAGE, output to UpscalerBlobs.UPSCALED)
    val rewritten = layers.map { tokens ->
        val blobEnd = 4 + tokens.blobs().size
        tokens.mapIndexed { index, token -> if (index in 4 until blobEnd) renamed[token] ?: token else token }
            .joinToString(" ")
    }
    return (lines.take(2) + rewritten).joinToString("\n", postfix = "\n")
}

/** An ncnn layer line reads: type, name, bottom count, top count, the bottoms, the tops, then parameters. */
private fun List<String>.blobs(): List<String> = subList(4, 4 + this[2].toInt() + this[3].toInt())
