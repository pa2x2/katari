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
 * says so. [passTextures] is the most textures one of their passes reads, and [compute] shaders run only where the
 * player has compute shaders. [lighter] is the preset of the same provider that costs the graphics chip less, which
 * the player offers when these drop frames; null when none does.
 */
data class PlayerShaders(
    val files: List<PlayerShaderFile>,
    val passTextures: Int,
    val madeForScale: Float = 1f,
    val compute: Boolean = false,
    val lighter: EnhancementPresetId? = null,
) : EnhancementWork {
    init {
        require(files.isNotEmpty())
        require(passTextures >= 0)
        require(madeForScale >= 1f)
    }

    val models: List<ModelArtifactDescriptor>
        get() = files.filterIsInstance<PlayerShaderFile.Downloaded>().map { it.model }.distinct()

    companion object {
        // mpv's vo_gpu, which the players draw with, reads each texture of a pass through a vertex attribute of its own
        // beside the position's, and OpenGL and OpenGL ES promise 16 of them. A pass reading more fails to link, and
        // mpv shows no picture.
        const val MOST_PASS_TEXTURES = 15
    }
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

/** What keeps this device's viewers from running the work, whoever provides it, or null when they run it. */
val EnhancementWork.limit: PlayerShaderLimit?
    get() = when (this) {
        is ImageSteps -> null
        is PlayerShaders -> when {
            compute && !playerRunsComputeShaders -> PlayerShaderLimit.ComputeShaders
            passTextures > PlayerShaders.MOST_PASS_TEXTURES -> PlayerShaderLimit.PassTextures
            else -> null
        }
    }

val EnhancementWork.runsHere: Boolean get() = limit == null

enum class PlayerShaderLimit {
    ComputeShaders,

    /** A pass reads more than [PlayerShaders.MOST_PASS_TEXTURES] textures. */
    PassTextures,
}

internal expect val playerRunsComputeShaders: Boolean
