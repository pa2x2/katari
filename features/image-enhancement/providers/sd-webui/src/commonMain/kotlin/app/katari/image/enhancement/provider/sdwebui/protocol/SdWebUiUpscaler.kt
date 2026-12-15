package app.katari.image.enhancement.provider.sdwebui.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One entry of `GET /sdapi/v1/upscalers`; [scale] is null for the plain resizes. */
@Serializable
internal data class SdWebUiUpscaler(
    val name: String,
    val scale: Double? = null,
)
