package app.katari.model.engine.compute

sealed interface ModelComputeStatus {
    val choice: ModelComputeDevice

    /** While Automatic checks [gpu] for the first time. */
    data class Checking(override val choice: ModelComputeDevice, val gpu: String) : ModelComputeStatus

    /** [gpu] is null after a GPU run crashed the app, when the GPU is not opened to name it. */
    data class OnGpu(override val choice: ModelComputeDevice, val gpu: String?) : ModelComputeStatus

    /** [gpu] names the GPU passed over, or is null without one or after a GPU run crashed the app. */
    data class OnCpu(
        override val choice: ModelComputeDevice,
        val reason: CpuReason,
        val gpu: String?,
    ) : ModelComputeStatus

    enum class CpuReason {
        Chosen,
        NoGpu,
        GpuCheckFailed,
        CpuFaster,
        GpuCrashed,
    }
}
