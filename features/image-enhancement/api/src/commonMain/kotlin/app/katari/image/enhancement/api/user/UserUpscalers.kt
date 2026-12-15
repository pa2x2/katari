package app.katari.image.enhancement.api.user

import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import java.io.InputStream

/**
 * Upscalers the user adds from files: PyTorch or safetensors checkpoints, built for the device as they are added, and
 * ready ncnn models. Each becomes a preset of its own, which series pick like any other. A model's preset comes from
 * its files' content, so the same files added on another device match the choices synced from this one.
 */
interface UserUpscalers {
    /** The provider the models' presets belong to. */
    val provider: ImageEnhancementProviderId

    val models: StateFlow<List<UserUpscaler>>

    /** Files being added now, and those that couldn't be, until [dismiss]. */
    val adding: StateFlow<List<UserUpscalerAdding>>

    /** Adds the checkpoint in [checkpoint]; the outcome shows in [adding] and then in [models]. */
    fun addCheckpoint(checkpoint: UserUpscalerFile)

    /** Adds the ncnn model of [graph], its `.param`, and [weights], its `.bin`, as [addCheckpoint] does. */
    fun addNcnn(graph: UserUpscalerFile, weights: UserUpscalerFile)

    fun dismiss(adding: UserUpscalerAdding)

    /**
     * How the profile knows the model [preset] picks, kept with its synced settings, so a device without the model can
     * still name it; null when [preset] isn't an added model or this profile never added it.
     */
    fun description(preset: ImageEnhancementPresetId): Flow<UserUpscalerDescription?>

    fun rename(preset: ImageEnhancementPresetId, name: String)

    suspend fun remove(preset: ImageEnhancementPresetId)
}

/** @property sizeBytes what the model takes on the device. */
data class UserUpscaler(
    val preset: ImageEnhancementPresetId,
    val description: UserUpscalerDescription,
    val sizeBytes: Long,
)

/**
 * @property fileName the name of the file it was added from, the `.param` for an ncnn model.
 * @property architecture the architecture's name as its authors give it, such as ESRGAN; null for an ncnn model.
 */
@Serializable
data class UserUpscalerDescription(
    val name: String,
    val fileName: String,
    val architecture: String?,
    val scale: Int,
) {
    // Scale and architecture read alike in every language, as the built-in models' names do
    val summary: String get() = "×$scale · ${architecture ?: "ncnn"}"
}

/** A file the user picked under [name], read once while it is added. */
class UserUpscalerFile(
    val name: String,
    val open: () -> InputStream,
)

/** A file being added, by the name it was picked under, or one that couldn't be, with [failure]. */
data class UserUpscalerAdding(
    val id: Long,
    val fileName: String,
    val failure: UserUpscalerFailure? = null,
)

sealed interface UserUpscalerFailure {
    /** Neither a PyTorch or safetensors checkpoint nor an ncnn graph that runs. */
    data object Unreadable : UserUpscalerFailure

    /** A checkpoint of an architecture other than ESRGAN, Compact and SPAN. */
    data object UnknownArchitecture : UserUpscalerFailure

    /** An architecture the device runs, in a variant it can't build. */
    data object Unbuildable : UserUpscalerFailure

    /** It scales by [scale], more than the [largest] that can be added. */
    data class UnsupportedScale(val scale: Int, val largest: Int) : UserUpscalerFailure

    /** It reads or writes other than red, green and blue, as models for one grey channel do. */
    data object NotColour : UserUpscalerFailure

    /** The file couldn't be read or the model couldn't be written, as when storage is full. */
    data object Storage : UserUpscalerFailure
}
