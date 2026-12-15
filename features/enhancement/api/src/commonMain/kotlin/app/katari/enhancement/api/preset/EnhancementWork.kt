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

/**
 * Shaders a video player runs over the picture, in order. A file may come more than once. [madeForScale] is the scale,
 * the shown picture's height over the video's, from which they look as meant; below it they still run, and the player
 * says so. [compute] shaders run only where the player has compute shaders.
 */
data class PlayerShaders(
    val files: List<PlayerShaderFile>,
    val madeForScale: Float = 1f,
    val compute: Boolean = false,
) : EnhancementWork {
    init {
        require(files.isNotEmpty())
        require(madeForScale >= 1f)
    }

    val models: List<ModelArtifactDescriptor>
        get() = files.filterIsInstance<PlayerShaderFile.Downloaded>().map { it.model }.distinct()
}

sealed interface PlayerShaderFile {
    /** The file [name] of the downloaded [model]. */
    data class Downloaded(
        val model: ModelArtifactDescriptor,
        val name: String,
    ) : PlayerShaderFile {
        init {
            require(model.files.any { it.name == name }) { "Model ${model.id.value} has no file '$name'" }
        }
    }

    /** A shader's whole [text], such as one the user added. */
    data class Text(val text: String) : PlayerShaderFile
}

/** Whether this device's viewers can run the work, whoever provides it. */
val EnhancementWork.runsHere: Boolean
    get() = when (this) {
        is ImageSteps -> true
        is PlayerShaders -> !compute || playerRunsComputeShaders
    }

internal expect val playerRunsComputeShaders: Boolean
