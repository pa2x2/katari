package app.katari.model.builder.architectures.rtdetr

import app.katari.model.builder.graph.BinaryOperation
import app.katari.model.builder.graph.NcnnWeight
import app.katari.model.builder.graph.activation
import app.katari.model.builder.graph.binary
import app.katari.model.builder.graph.gemmParams
import app.katari.model.builder.graph.params
import app.katari.model.builder.graph.scalar
import app.katari.model.builder.tensor.Tensor
import kotlin.math.ln
import kotlin.math.pow

private const val CLASS_LOGITS = "out0"
private const val BOXES = "out1"

internal fun RtDetrV2Builder.decoder(encoded: EncodedLevels) {
    val size = config.decoderSize
    val rows = encoded.maps.zip(encoded.sides).mapIndexed { index, (map, side) ->
        val projected = normalizedConvolution(
            map,
            "model.decoder_input_proj.$index",
            convolution = "0",
            norm = "1",
            epsilon = config.batchNormEpsilon,
        )
        toRows(projected, size, side * side)
    }
    val source = graph.layer("Concat", rows, params { this[0] = 0 })
    val anchors = anchors(encoded.sides)
    val masked = graph.binary(source, graph.memory(anchors.valid), BinaryOperation.Multiply)
    val memory = layerNorm(linear(masked, "model.enc_output.0"), "model.enc_output.1")
    val scores = linear(memory, "model.enc_score_head")
    val coordinates = add(mlp(memory, "model.enc_bbox_head", 3), graph.memory(anchors.logits))
    val best = graph.layer(
        "Reduction",
        listOf(scores),
        params {
            this[0] = REDUCTION_MAX
            this[1] = 0
            this[3] = listOf(1)
            this[4] = 0
            this[5] = 1
        },
    )
    val (selectedCoordinates, selectedQueries) = graph.add(
        "TopKGather",
        listOf(best, coordinates, memory),
        params { this[0] = config.queries },
        outputs = listOf(graph.blob(), graph.blob()),
    ).outputs
    var reference = graph.layer("Sigmoid", listOf(selectedCoordinates))
    var x = selectedQueries
    val heads = config.decoderHeads
    val samples = config.decoderLevels * config.decoderPoints
    val columns = heads * samples * 2
    val centres = spreadMatrix(columns, first = 0)
    val extents = spreadMatrix(columns, first = 2)
    repeat(config.decoderLayers) { layer ->
        val name = "model.decoder.layers.$layer"
        val position = mlp(reference, "model.decoder.query_pos_head", 2)
        val queryKey = add(x, position)
        x = layerNorm(add(x, attention(queryKey, queryKey, x, "$name.self_attn", heads)), "$name.self_attn_layer_norm")
        val query = add(x, position)
        val value = linear(source, "$name.encoder_attn.value_proj")
        val offsets = linear(query, "$name.encoder_attn.sampling_offsets")
        val centre = spread(reference, centres)
        val extent = spread(reference, extents)
        val scale = offsetScale(weight("$name.encoder_attn.n_points_scale").values(), heads)
        val scaledOffsets = graph.binary(offsets, graph.memory(scale), BinaryOperation.Multiply)
        val locations = add(centre, graph.binary(scaledOffsets, extent, BinaryOperation.Multiply))
        val attentionWeights = softmaxPerHead(linear(query, "$name.encoder_attn.attention_weights"), heads, samples)
        val sampled = graph.layer(
            "MultiScaleDeformableAttention",
            listOf(value, locations, attentionWeights),
            params {
                this[0] = heads
                this[1] = config.decoderPoints
                this[2] = encoded.sides.flatMap { listOf(it, it) }
            },
        )
        x = layerNorm(add(x, linear(sampled, "$name.encoder_attn.output_proj")), "$name.encoder_attn_layer_norm")
        val feedForward = linear(graph.activation(linear(x, "$name.fc1"), config.decoderActivation), "$name.fc2")
        x = layerNorm(add(x, feedForward), "$name.final_layer_norm")
        val refined = add(mlp(x, "model.decoder.bbox_embed.$layer", 3), inverseSigmoid(reference))
        reference = if (layer == config.decoderLayers - 1) {
            graph.add("Sigmoid", listOf(refined), outputs = listOf(BOXES)).outputs.single()
        } else {
            graph.layer("Sigmoid", listOf(refined))
        }
    }
    val last = "model.decoder.class_embed.${config.decoderLayers - 1}"
    val classWeight = weight("$last.weight")
    graph.add(
        "Gemm",
        listOf(x),
        gemmParams(classWeight.shape[0], size, bias = true),
        listOf(NcnnWeight(classWeight, true), NcnnWeight(weight("$last.bias"), true)),
        listOf(CLASS_LOGITS),
    )
}

private const val REDUCTION_MAX = 4
private const val UNARY_LOG = 8

private class Anchors(val logits: Tensor, val valid: Tensor)

/**
 * One anchor per encoder position: its cell centre and a size that doubles per level, as logits. Anchors too close
 * to the border are invalid: their logit is the largest float and their memory row is zeroed.
 */
private fun anchors(sides: List<Int>, gridSize: Float = 0.05f, margin: Float = 0.01f): Anchors {
    val boxes = sides.flatMapIndexed { level, side ->
        val extent = (gridSize * 2.0.pow(level)).toFloat()
        (0 until side * side).map { cell ->
            floatArrayOf((cell % side + 0.5f) / side, (cell / side + 0.5f) / side, extent, extent)
        }
    }
    val valid = boxes.map { box -> box.all { it > margin && it < 1 - margin } }
    val logits = FloatArray(boxes.size * 4)
    boxes.forEachIndexed { index, box ->
        for (coordinate in 0 until 4) {
            val value = box[coordinate]
            logits[index * 4 + coordinate] = if (valid[index]) ln(value / (1 - value)) else Float.MAX_VALUE
        }
    }
    val mask = FloatArray(boxes.size) { if (valid[it]) 1f else 0f }
    return Anchors(Tensor.of(listOf(boxes.size, 4), logits), Tensor.of(listOf(boxes.size, 1), mask))
}

/**
 * A constant (columns × 4) matrix that, multiplied with a reference box (x, y, w, h), repeats its pair at [first]
 * (0 for the centre, 2 for the extent) across the sampling-offset columns, which alternate x and y.
 */
private fun spreadMatrix(columns: Int, first: Int): Tensor {
    val values = FloatArray(columns * 4)
    for (column in 0 until columns) values[column * 4 + first + column % 2] = 1f
    return Tensor.of(listOf(columns, 4), values)
}

private fun RtDetrV2Builder.spread(reference: String, matrix: Tensor): String = graph.layer(
    "Gemm",
    listOf(reference),
    gemmParams(matrix.shape[0], 4, bias = false),
    listOf(NcnnWeight(matrix, true)),
)

/** Each sampling point's offset scale (its level's points scale times the decoder's offset scale), per x and y. */
private fun RtDetrV2Builder.offsetScale(pointsScale: FloatArray, heads: Int): Tensor {
    val perHead = pointsScale.flatMap {
        val scaled = it * config.decoderOffsetScale
        listOf(scaled, scaled)
    }
    val values = (0 until heads).flatMap { perHead }.toFloatArray()
    return Tensor.of(listOf(1, values.size), values)
}

/** Softmax over each head's level × point weights; the result keeps one row per query. */
private fun RtDetrV2Builder.softmaxPerHead(weights: String, heads: Int, samples: Int): String {
    val perHead = graph.layer(
        "Reshape",
        listOf(weights),
        params {
            this[0] = samples
            this[1] = heads
            this[2] = -1
        },
    )
    val normalized = graph.layer(
        "Softmax",
        listOf(perHead),
        params {
            this[0] = 2
            this[1] = 1
        },
    )
    return graph.layer(
        "Reshape",
        listOf(normalized),
        params {
            this[0] = heads * samples
            this[1] = -1
        },
    )
}

private fun RtDetrV2Builder.inverseSigmoid(x: String, epsilon: Float = 1e-5f): String {
    val clipped = clip(x, 0f, 1f)
    val numerator = clip(clipped, epsilon, Float.MAX_VALUE)
    val denominator = clip(graph.scalar(clipped, BinaryOperation.ReverseSubtract, 1f), epsilon, Float.MAX_VALUE)
    return graph.layer(
        "UnaryOp",
        listOf(graph.binary(numerator, denominator, BinaryOperation.Divide)),
        params { this[0] = UNARY_LOG },
    )
}

private fun RtDetrV2Builder.clip(x: String, minimum: Float, maximum: Float): String = graph.layer(
    "Clip",
    listOf(x),
    params {
        this[0] = minimum
        this[1] = maximum
    },
)
