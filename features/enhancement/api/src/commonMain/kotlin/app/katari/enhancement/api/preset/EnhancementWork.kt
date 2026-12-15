package app.katari.enhancement.api.preset

import app.katari.enhancement.api.step.ImageEnhancementStepId
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor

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

/** User shaders a video player runs over the picture, in order. A file may come more than once. */
data class PlayerShaders(
    val files: List<PlayerShaderFile>,
) : EnhancementWork {
    init {
        require(files.isNotEmpty())
    }

    val models: List<ModelArtifactDescriptor> get() = files.map { it.model }.distinct()
}

/** The file [name] of the downloaded [model]. */
data class PlayerShaderFile(
    val model: ModelArtifactDescriptor,
    val name: String,
) {
    init {
        require(model.files.any { it.name == name }) { "Model ${model.id.value} has no file '$name'" }
    }
}
