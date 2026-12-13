package app.katari.model.builder.architectures.visionencoderdecoder

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal class VisionEncoderDecoderConfig(val encoder: TransformerConfig, val decoder: TransformerConfig)

@Serializable
internal class TransformerConfig(
    @SerialName("hidden_size") val hiddenSize: Int,
    @SerialName("num_hidden_layers") val layers: Int,
    @SerialName("num_attention_heads") val heads: Int,
    @SerialName("layer_norm_eps") val layerNormEpsilon: Float,
    @SerialName("hidden_act") val activation: String,
    @SerialName("patch_size") val patchSize: Int = 0,
    @SerialName("image_size") val imageSize: Int = 0,
)
