package app.katari.image.enhancement.provider.sdwebui.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One entry of `GET /sdapi/v1/upscalers`; [scale] is null for the plain resizes. */
@Serializable
internal data class SdWebUiUpscaler(
    val name: String,
    val scale: Double? = null,
)

/** `POST /sdapi/v1/extra-single-image`, which upscales [image], a base64 PNG, [scale] times with [upscaler]. */
@Serializable
internal data class SdWebUiUpscaleRequest(
    val image: String,
    @SerialName("upscaling_resize") val scale: Int,
    @SerialName("upscaler_1") val upscaler: String,
)

/** What `POST /sdapi/v1/extra-single-image` answers: [image] is the upscaled image as a base64 PNG. */
@Serializable
internal data class SdWebUiUpscaleAnswer(
    val image: String,
)
