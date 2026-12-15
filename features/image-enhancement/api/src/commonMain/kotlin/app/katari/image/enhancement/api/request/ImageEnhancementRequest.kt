package app.katari.image.enhancement.api.request

import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.model.image.ImageSize
import app.katari.model.image.ModelImage

/**
 * @property shownSize the largest size the image is shown at, in screen pixels; an image already this large is not
 * enhanced. Null when it isn't known, as for work done ahead of reading.
 */
data class ImageEnhancementRequest(
    val image: ModelImage,
    val preset: ImageEnhancementPresetId,
    val shownSize: ImageSize? = null,
)
