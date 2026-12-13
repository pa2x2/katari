package app.katari.model.builder.architectures.rtdetr

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal class RtDetrV2Config(
    @SerialName("backbone_config") val backbone: RtDetrResNetConfig = RtDetrResNetConfig(),
    @SerialName("batch_norm_eps") val batchNormEpsilon: Float,
    @SerialName("layer_norm_eps") val layerNormEpsilon: Float,
    @SerialName("activation_function") val activation: String,
    @SerialName("encoder_hidden_dim") val encoderHiddenSize: Int,
    @SerialName("positional_encoding_temperature") val positionalEncodingTemperature: Double,
    @SerialName("feat_strides") val featureStrides: List<Int>,
    @SerialName("encode_proj_layers") val encodedLevels: List<Int>,
    @SerialName("encoder_layers") val encoderLayers: Int,
    @SerialName("encoder_attention_heads") val encoderHeads: Int,
    @SerialName("encoder_activation_function") val encoderActivation: String,
    @SerialName("d_model") val decoderSize: Int,
    @SerialName("num_queries") val queries: Int,
    @SerialName("decoder_attention_heads") val decoderHeads: Int,
    @SerialName("decoder_n_levels") val decoderLevels: Int,
    @SerialName("decoder_n_points") val decoderPoints: Int,
    @SerialName("decoder_layers") val decoderLayers: Int,
    @SerialName("decoder_offset_scale") val decoderOffsetScale: Float,
    @SerialName("decoder_activation_function") val decoderActivation: String,
)

/** Hugging Face leaves a field at its default out of `config.json`; these defaults are `RTDetrResNetConfig`'s. */
@Serializable
internal class RtDetrResNetConfig(
    val depths: List<Int> = listOf(3, 4, 6, 3),
    @SerialName("out_indices") val outputStages: List<Int> = listOf(2, 3, 4),
)
