package app.katari.image.enhancement.api.result

import app.katari.image.enhancement.api.preparation.ImageEnhancementPreparation
import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import app.katari.model.image.ImageContentKey
import app.katari.model.image.ImageSize
import java.io.InputStream
import kotlin.time.Duration

sealed interface ImageEnhancementExecution {
    /** @property took how long enhancing [image] took, or null when it was enhanced earlier and kept. */
    data class Success(
        val image: EnhancedImage,
        val took: Duration?,
    ) : ImageEnhancementExecution

    /** A prerequisite changed after preparation, for example a model was deleted. */
    data class PreparationChanged(
        val preparation: ImageEnhancementPreparation,
    ) : ImageEnhancementExecution

    /** [provider]'s server didn't answer; the image may enhance once it does. */
    data class Unreachable(
        val provider: ImageEnhancementProviderId,
    ) : ImageEnhancementExecution

    /** The provider could not enhance the image, including a remote service's refusals and limits. */
    data class Failed(
        val message: String? = null,
    ) : ImageEnhancementExecution
}

/**
 * The enhanced [original], [scale] times as wide and high, in [bands] of full-width rows from the top, so tall strips
 * never need one bitmap of their whole height.
 */
class EnhancedImage(
    val original: ImageContentKey,
    val size: ImageSize,
    val scale: Int,
    val bands: List<EnhancedImageBand>,
) {
    init {
        require(bands.isNotEmpty())
        require(bands.first().top == 0 && bands.zipWithNext().all { (a, b) -> b.top == a.top + a.height })
        require(bands.last().let { it.top + it.height } == size.height)
    }
}

/** Rows [top] until [top] + [height] of an [EnhancedImage], encoded as an image that [open] reads. */
class EnhancedImageBand(
    val top: Int,
    val height: Int,
    private val read: () -> InputStream,
) {
    init {
        require(top >= 0 && height > 0)
    }

    /** Fails with an IO error when the stored result was removed meanwhile, so hosts show the original instead. */
    fun open(): InputStream = read()
}
