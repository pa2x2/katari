package app.katari.image.enhancement.api.preset

import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import app.katari.image.enhancement.api.step.ImageEnhancementStepId

@JvmInline
value class ImageEnhancementPresetId(
    val value: String,
) {
    init {
        require(ID_PATTERN.matches(value)) { "Invalid image enhancement preset id: '$value'" }
    }

    private companion object {
        val ID_PATTERN = Regex("""[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*""")
    }
}

/** Whether an image is drawn in shades of grey, as most manga pages are, or in colour. */
enum class ImageColouring {
    Grey,
    Colour,
}

/**
 * Steps [provider] recommends, run in order. Models do best on what they were trained on, so grey and colour images
 * each name their own steps.
 */
data class ImageEnhancementPreset(
    val id: ImageEnhancementPresetId,
    val provider: ImageEnhancementProviderId,
    val displayName: String,
    val description: String,
    val greySteps: List<ImageEnhancementStepId>,
    val colourSteps: List<ImageEnhancementStepId>,
) {
    init {
        require(displayName.isNotBlank())
        require(description.isNotBlank())
        require(greySteps.isNotEmpty() && colourSteps.isNotEmpty())
    }

    fun steps(colouring: ImageColouring): List<ImageEnhancementStepId> = when (colouring) {
        ImageColouring.Grey -> greySteps
        ImageColouring.Colour -> colourSteps
    }
}
