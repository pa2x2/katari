package app.katari.model.builder.architectures.rtdetr

import app.katari.model.builder.graph.params

/** ResNet-vd with bottleneck layers; returns the feature maps of the configured output stages, shallowest first. */
internal fun RtDetrV2Builder.backbone(input: String): List<String> {
    val prefix = "model.backbone.model"
    var x = (0 until STEM_CONVOLUTIONS).fold(input) { previous, index ->
        normalizedConvolution(previous, "$prefix.embedder.embedder.$index", if (index == 0) 2 else 1, "relu")
    }
    x = graph.layer(
        "Pooling",
        listOf(x),
        params {
            this[0] = 0
            this[1] = 3
            this[2] = 2
            this[3] = 1
            this[5] = 1
        },
    )
    val features = mutableListOf<String>()
    config.backbone.depths.forEachIndexed { stage, depth ->
        repeat(depth) { layer ->
            val name = "$prefix.encoder.stages.$stage.layers.$layer"
            val stride = if (stage > 0 && layer == 0) 2 else 1
            var y = normalizedConvolution(x, "$name.layer.0", activation = "relu")
            y = normalizedConvolution(y, "$name.layer.1", stride, "relu")
            y = normalizedConvolution(y, "$name.layer.2")
            val shortcut = when {
                stride == 2 -> normalizedConvolution(averageDownsample(x), "$name.shortcut.1")
                layer == 0 -> normalizedConvolution(x, "$name.shortcut")
                else -> x
            }
            x = graph.layer("ReLU", listOf(add(y, shortcut)))
        }
        // Stage numbers count the stem as stage 0.
        if (stage + 1 in config.backbone.outputStages) features += x
    }
    return features
}

private const val STEM_CONVOLUTIONS = 3

/** The "vd" shortcut: 2×2 average pooling instead of a strided 1×1 convolution. */
private fun RtDetrV2Builder.averageDownsample(x: String): String = graph.layer(
    "Pooling",
    listOf(x),
    params {
        this[0] = 1
        this[1] = 2
        this[2] = 2
        this[3] = 0
        this[5] = 0
        this[6] = 1
    },
)
