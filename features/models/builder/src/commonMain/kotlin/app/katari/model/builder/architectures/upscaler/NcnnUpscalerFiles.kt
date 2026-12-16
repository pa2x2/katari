package app.katari.model.builder.architectures.upscaler

import app.katari.model.builder.UnsupportedModelException
import java.io.File

/**
 * Takes a ready ncnn upscaler as it is, writing [UpscalerFiles.GRAPH] with its single input and output renamed to
 * [UpscalerBlobs]'s, and its weights as [UpscalerFiles.WEIGHTS]. What it reads and writes only shows once it runs, so
 * the caller writes [UpscalerFiles.FORMAT]. Throws [UpscalerBuildException.Unreadable] for a graph without a single
 * input and output.
 */
fun takeNcnnUpscaler(graph: File, weights: File, output: (name: String) -> File) {
    val renamed = try {
        withUpscalerBlobs(graph.readText())
    } catch (error: UnsupportedModelException) {
        throw UpscalerBuildException.Unreadable(error)
    } catch (error: RuntimeException) {
        throw UpscalerBuildException.Unreadable(error)
    }
    output(UpscalerFiles.GRAPH).writeText(renamed)
    weights.copyTo(output(UpscalerFiles.WEIGHTS), overwrite = true)
}

/** [param], an ncnn graph, with its one input and its one output renamed to [UpscalerBlobs]'s. */
internal fun withUpscalerBlobs(param: String): String {
    val lines = param.lines().filter(String::isNotBlank)
    val layers = lines.drop(2).map { it.trim().split(Regex("\\s+")) }
    val bottoms = layers.flatMap { it.blobs().take(it[2].toInt()) }.toSet()
    val tops = layers.flatMap { it.blobs().drop(it[2].toInt()) }
    val input = layers.filter { it[0] == "Input" }.flatMap { it.blobs() }.singleOrNull()
        ?: throw UnsupportedModelException("graph without a single input")
    val output = tops.filterNot { it in bottoms }.singleOrNull()
        ?: throw UnsupportedModelException("graph without a single output")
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
