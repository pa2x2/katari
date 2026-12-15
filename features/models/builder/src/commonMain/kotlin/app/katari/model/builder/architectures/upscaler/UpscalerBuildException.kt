package app.katari.model.builder.architectures.upscaler

/** Why a file the user brought didn't become an upscaler. */
sealed class UpscalerBuildException(message: String?, cause: Throwable? = null) : Exception(message, cause) {
    /** The file is no PyTorch or safetensors checkpoint, or no ncnn graph, that the builder reads. */
    class Unreadable(cause: Throwable) : UpscalerBuildException(cause.message, cause)

    /** The checkpoint's tensors match none of the architectures the builder knows. */
    class UnknownArchitecture : UpscalerBuildException("an upscaler of none of the known architectures")

    /** The architecture is known, but this checkpoint uses something of it the builder can't express in ncnn. */
    class Unbuildable(cause: Throwable) : UpscalerBuildException(cause.message, cause)
}
