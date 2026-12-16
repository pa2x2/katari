package app.katari.enhancement.api.request

import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.model.image.ImageSize
import app.katari.model.image.ModelImage

/**
 * @property shownSize the largest size the image is shown at, in screen pixels; an image already this large is not
 * enhanced. Null when it isn't known, as for work done ahead of reading.
 */
data class ImageEnhancementRequest(
    val image: ModelImage,
    val preset: EnhancementPresetId,
    val shownSize: ImageSize? = null,
)
