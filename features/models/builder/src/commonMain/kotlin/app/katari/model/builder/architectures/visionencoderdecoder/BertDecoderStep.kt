package app.katari.model.builder.architectures.visionencoderdecoder

import app.katari.model.builder.graph.BinaryOperation
import app.katari.model.builder.graph.NcnnGraph
import app.katari.model.builder.graph.NcnnWeight
import app.katari.model.builder.graph.attention
import app.katari.model.builder.graph.binary
import app.katari.model.builder.graph.gelu
import app.katari.model.builder.graph.gemmParams
import app.katari.model.builder.graph.linear
import app.katari.model.builder.graph.params
import app.katari.model.builder.tensor.row

/**
 * One decoder step for one token, with ncnn's attention caches.
 *
 * Inputs: `ids` and `pos`, the token and its position (one int each); `enc`, the encoder output, read only while the
 * cross-attention caches are empty; and per layer i the caches `sk<i>`, `sv<i>` (self-attention) and `ck<i>`, `cv<i>`
 * (cross-attention), empty on the first step. Outputs: `logits` over the vocabulary and the grown caches
 * `sk<i>_out`, `sv<i>_out`, `ck<i>_out`, `cv<i>_out` to feed into the next step.
 */
internal fun Weights.bertDecoderStep(config: TransformerConfig): NcnnGraph {
    val graph = NcnnGraph()
    val epsilon = config.layerNormEpsilon
    val prefix = "decoder.bert"
    graph.input("ids", "pos", "enc")
    graph.input(*(0 until config.layers).flatMap { listOf("sk$it", "sv$it", "ck$it", "cv$it") }.toTypedArray())
    val words = this["$prefix.embeddings.word_embeddings.weight"]
    val places = this["$prefix.embeddings.position_embeddings.weight"]
    // Every decoder token has token type 0, so its embedding joins the position table as the bias.
    val tokenType = this["$prefix.embeddings.token_type_embeddings.weight"].row(0)
    val word = graph.layer(
        "Embed",
        listOf("ids"),
        params {
            this[0] = config.hiddenSize
            this[1] = words.shape[0]
            this[2] = 0
            this[3] = words.size
        },
        listOf(NcnnWeight(words, true)),
    )
    val place = graph.layer(
        "Embed",
        listOf("pos"),
        params {
            this[0] = config.hiddenSize
            this[1] = places.shape[0]
            this[2] = 1
            this[3] = places.size
        },
        listOf(NcnnWeight(places, true), NcnnWeight(tokenType, false)),
    )
    var x = graph.layerNorm(
        graph.binary(word, place, BinaryOperation.Add),
        this,
        "$prefix.embeddings.LayerNorm",
        epsilon,
    )
    repeat(config.layers) { index ->
        val name = "$prefix.encoder.layer.$index"
        val selfAttended = graph.attention(
            inputs = listOf(x, "sk$index", "sv$index"),
            heads = config.heads,
            query = projection("$name.attention.self.query"),
            key = projection("$name.attention.self.key"),
            value = projection("$name.attention.self.value"),
            output = projection("$name.attention.output.dense"),
            cache = true,
            outputs = listOf(graph.blob(), "sk${index}_out", "sv${index}_out"),
        ).first()
        x =
            graph.layerNorm(
                graph.binary(x, selfAttended, BinaryOperation.Add),
                this,
                "$name.attention.output.LayerNorm",
                epsilon,
            )
        val crossAttended = graph.attention(
            inputs = listOf(x, "enc", "ck$index", "cv$index"),
            heads = config.heads,
            query = projection("$name.crossattention.self.query"),
            key = projection("$name.crossattention.self.key"),
            value = projection("$name.crossattention.self.value"),
            output = projection("$name.crossattention.output.dense"),
            cache = true,
            outputs = listOf(graph.blob(), "ck${index}_out", "cv${index}_out"),
        ).first()
        x =
            graph.layerNorm(
                graph.binary(x, crossAttended, BinaryOperation.Add),
                this,
                "$name.crossattention.output.LayerNorm",
                epsilon,
            )
        val feedForward = graph.linear(
            graph.gelu(graph.linear(x, projection("$name.intermediate.dense"))),
            projection("$name.output.dense"),
        )
        x = graph.layerNorm(graph.binary(x, feedForward, BinaryOperation.Add), this, "$name.output.LayerNorm", epsilon)
    }
    val head = "decoder.cls.predictions"
    x =
        graph.layerNorm(
            graph.gelu(graph.linear(x, projection("$head.transform.dense"))),
            this,
            "$head.transform.LayerNorm",
            epsilon,
        )
    val vocabulary = projection("$head.decoder")
    graph.add(
        "Gemm",
        listOf(x),
        gemmParams(vocabulary.weight.shape[0], vocabulary.weight.shape[1], bias = true),
        listOf(NcnnWeight(vocabulary.weight, true), NcnnWeight(vocabulary.bias, true)),
        listOf("logits"),
    )
    return graph
}
