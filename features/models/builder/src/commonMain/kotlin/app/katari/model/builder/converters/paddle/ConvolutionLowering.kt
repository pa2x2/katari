package app.katari.model.builder.converters.paddle

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.paddle.PaddleOp
import app.katari.model.builder.graph.NcnnParams
import app.katari.model.builder.graph.NcnnWeight
import app.katari.model.builder.graph.params
import app.katari.model.builder.tensor.reshaped
import app.katari.model.builder.tensor.transposed

/** ncnn's pad value for Paddle's (and TensorFlow's) "SAME": the odd extra pixel goes after, at the bottom right. */
private const val SAME_UPPER = -233
private const val POOLING_SAME_UPPER = 2

private class Padding(val top: Int, val bottom: Int, val left: Int, val right: Int)

/** null for "SAME", which ncnn works out from the input size at run time. */
private fun PaddleOp.explicitPadding(): Padding? {
    if (text("data_format") != "NCHW") throw UnsupportedModelException("$kind in ${text("data_format")} layout")
    return when (val algorithm = text("padding_algorithm") ?: "EXPLICIT") {
        "SAME" -> null
        "EXPLICIT" -> {
            val paddings = ints("paddings") ?: missing("paddings")
            when (paddings.size) {
                2 -> Padding(paddings[0], paddings[0], paddings[1], paddings[1])
                4 -> Padding(paddings[0], paddings[1], paddings[2], paddings[3])
                else -> throw UnsupportedModelException("$kind with ${paddings.size} paddings")
            }
        }
        else -> throw UnsupportedModelException("$kind with $algorithm padding")
    }
}

private fun NcnnParams.setPadding(padding: Padding?) {
    if (padding == null) {
        this[4] = SAME_UPPER
    } else {
        this[4] = padding.left
        this[15] = padding.right
        this[14] = padding.top
        this[16] = padding.bottom
    }
}

internal fun PaddleLowering.convolution(op: PaddleOp, depthwise: Boolean) {
    val weight = values.tensor(op.inputs[1])
    val (outputs, _, kernelHeight, kernelWidth) = weight.shape
    val groups = op.int("groups") ?: 1
    if (isFlat(op.inputs[0])) {
        if (kernelHeight != 1 || kernelWidth != 1 || groups != 1) {
            throw UnsupportedModelException("spatial convolution of a pooled vector")
        }
        val layer = emit(
            "InnerProduct",
            op,
            params {
                this[0] = outputs
                this[1] = 0
                this[2] = weight.size
            },
            listOf(NcnnWeight(weight.reshaped(outputs, -1), true)),
        )
        markFlat(layer.outputs.single())
        return
    }
    val padding = op.explicitPadding()
    // Paddle ignores the dilation of a SAME-padded convolution.
    val dilations = if (padding == null) listOf(1, 1) else op.ints("dilations") ?: op.missing("dilations")
    val strides = op.ints("strides") ?: op.missing("strides")
    val convolutionParams = params {
        this[0] = outputs
        this[1] = kernelWidth
        this[11] = kernelHeight
        this[2] = dilations[1]
        this[12] = dilations[0]
        this[3] = strides[1]
        this[13] = strides[0]
        setPadding(padding)
        this[5] = 0
        this[6] = weight.size
        if (depthwise || groups != 1) this[7] = groups
    }
    val type = if (7 in convolutionParams) "ConvolutionDepthWise" else "Convolution"
    emit(type, op, convolutionParams, listOf(NcnnWeight(weight, true)))
}

internal fun PaddleLowering.deconvolution(op: PaddleOp) {
    val weight = values.tensor(op.inputs[1])
    if ((op.int("groups") ?: 1) != 1 || !op.ints("output_padding").isNullOrEmpty()) {
        throw UnsupportedModelException("grouped or output-padded deconvolution")
    }
    val (_, outputs, kernelHeight, kernelWidth) = weight.shape
    val padding = op.explicitPadding() ?: throw UnsupportedModelException("deconvolution with SAME padding")
    val dilations = op.ints("dilations") ?: op.missing("dilations")
    val strides = op.ints("strides") ?: op.missing("strides")
    val deconvolutionParams = params {
        this[0] = outputs
        this[1] = kernelWidth
        this[11] = kernelHeight
        this[2] = dilations[1]
        this[12] = dilations[0]
        this[3] = strides[1]
        this[13] = strides[0]
        setPadding(padding)
        this[5] = 0
        this[6] = weight.size
    }
    emit("Deconvolution", op, deconvolutionParams, listOf(NcnnWeight(weight.transposed(1, 0, 2, 3), true)))
}

internal fun PaddleLowering.batchNorm(op: PaddleOp) {
    val (mean, variance, scale, bias) = op.inputs.subList(1, 5).map(values::tensor)
    val normParams = params {
        this[0] = mean.size
        this[1] = (op.double("epsilon") ?: op.missing("epsilon")).toFloat()
    }
    emit("BatchNorm", op, normParams, listOf(scale, mean, variance, bias).map { NcnnWeight(it, false) })
}

internal fun PaddleLowering.pooling(op: PaddleOp) {
    val kind = when (op.text("pooling_type")) {
        "max" -> 0
        "avg" -> 1
        else -> throw UnsupportedModelException("${op.text("pooling_type")} pooling")
    }
    val size = values.integers(op.inputs[1]).map(Long::toInt)
    if (op.bool("global_pooling") == true || (op.bool("adaptive") == true && size == listOf(1, 1))) {
        val layer = emit(
            "Pooling",
            op,
            params {
                this[0] = kind
                this[4] = 1
            },
        )
        markFlat(layer.outputs.single())
        return
    }
    if (op.bool("adaptive") == true) throw UnsupportedModelException("adaptive pooling to $size")
    val strides = op.ints("strides") ?: op.missing("strides")
    val padding = op.explicitPadding()
    val poolingParams = params {
        this[0] = kind
        this[1] = size[1]
        this[11] = size[0]
        this[2] = strides[1]
        this[12] = strides[0]
        if (padding == null) {
            this[5] = POOLING_SAME_UPPER
        } else {
            this[3] = padding.left
            this[14] = padding.right
            this[13] = padding.top
            this[15] = padding.bottom
            this[5] = if (op.bool("ceil_mode") == true) 0 else 1
        }
        this[6] = if (op.bool("exclusive") != false) 0 else 1
    }
    emit("Pooling", op, poolingParams)
}
