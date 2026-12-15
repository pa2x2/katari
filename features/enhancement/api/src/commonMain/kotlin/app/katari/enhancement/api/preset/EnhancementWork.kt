package app.katari.enhancement.api.preset

import app.katari.enhancement.api.step.ImageEnhancementStepId

/** What runs a preset, which decides the medium it enhances. */
sealed interface EnhancementWork

/** Whether an image is drawn in shades of grey, as most manga pages are, or in colour. */
enum class ImageColouring {
    Grey,
    Colour,
}

/**
 * Steps run in order on still images. Models do best on what they were trained on, so grey and colour images each name
 * their own steps.
 */
data class ImageSteps(
    val grey: List<ImageEnhancementStepId>,
    val colour: List<ImageEnhancementStepId>,
) : EnhancementWork {
    init {
        require(grey.isNotEmpty() && colour.isNotEmpty())
    }

    val all: List<ImageEnhancementStepId> get() = (grey + colour).distinct()

    fun steps(colouring: ImageColouring): List<ImageEnhancementStepId> = when (colouring) {
        ImageColouring.Grey -> grey
        ImageColouring.Colour -> colour
    }
}
