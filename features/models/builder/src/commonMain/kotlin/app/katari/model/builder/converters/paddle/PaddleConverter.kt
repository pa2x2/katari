package app.katari.model.builder.converters.paddle

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.paddle.readPaddleParameters
import app.katari.model.builder.formats.paddle.readPaddleProgram
import app.katari.model.builder.graph.NcnnGraph
import java.io.File

/**
 * Converts a Paddle inference program (`inference.json` and its `.pdiparams`) with one input and one output into an
 * ncnn graph whose blobs are `in0` and `out0`.
 */
internal fun convertPaddleModel(program: File, parameters: File): NcnnGraph {
    val ops = readPaddleProgram(program)
    val names = ops.mapNotNull { it.parameterName }.sorted()
    val tensors = readPaddleParameters(parameters)
    if (names.size != tensors.size) {
        throw UnsupportedModelException("program names ${names.size} parameters, the file holds ${tensors.size}")
    }
    val values = ProgramValues(ops, names.zip(tensors).toMap())
    val lowering = PaddleLowering(values)
    fuseSelfAttention(values.fold(ops), values).forEach(lowering::lower)
    val output = lowering.output ?: throw UnsupportedModelException("program without an output")
    return lowering.graph.apply {
        foldIntoProducers(output)
        renameBlob(output, OUTPUT)
    }
}

private const val OUTPUT = "out0"

private fun NcnnGraph.renameBlob(from: String, to: String) {
    layers.forEach { layer ->
        layer.outputs = layer.outputs.map { if (it == from) to else it }
        layer.inputs.replaceAll { if (it == from) to else it }
    }
}
