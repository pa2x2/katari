package app.katari.image.enhancement.api.step

import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId

@JvmInline
value class ImageEnhancementStepId(
    val value: String,
) {
    init {
        require(ID_PATTERN.matches(value)) { "Invalid image enhancement step id: '$value'" }
    }

    private companion object {
        val ID_PATTERN = Regex("""[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*""")
    }
}

/**
 * Catalog description of one processing step of [provider].
 *
 * @property scale how many output pixels a source pixel becomes along each side: 1 for steps that keep the size, such
 * as JPEG cleanup.
 */
data class KnownImageEnhancementStep(
    val id: ImageEnhancementStepId,
    val provider: ImageEnhancementProviderId,
    val displayName: String,
    val description: String,
    val scale: Int,
) {
    init {
        require(displayName.isNotBlank())
        require(description.isNotBlank())
        require(scale >= 1)
    }
}
