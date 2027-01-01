package app.katari.model.compute.ui

import androidx.compose.runtime.Composable
import app.katari.model.engine.compute.ModelComputeDevice
import app.katari.model.engine.compute.ModelComputeStatus
import app.katari.model.engine.compute.ModelComputeStatus.CpuReason
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/** The choice made and, where it doesn't say so itself, where models run: "Automatic · GPU: Mali-G78". */
@Composable
fun modelComputeSummary(status: ModelComputeStatus): String {
    val where = when (status) {
        is ModelComputeStatus.Checking -> return modelComputeChoiceName(status.choice)
        is ModelComputeStatus.OnGpu -> gpuName(status.gpu)
        is ModelComputeStatus.OnCpu -> when (status.reason) {
            CpuReason.Chosen -> stringResource(MR.strings.model_compute_cpu)
            CpuReason.NoGpu -> stringResource(MR.strings.model_compute_cpu_no_gpu)
            CpuReason.GpuCheckFailed -> stringResource(MR.strings.model_compute_cpu_gpu_check_failed)
            CpuReason.CpuFaster -> stringResource(MR.strings.model_compute_cpu_faster)
            CpuReason.GpuCrashed -> stringResource(MR.strings.model_compute_cpu_gpu_crashed)
        }
    }
    val chosenPlace = status.choice == ModelComputeDevice.Cpu ||
        (status.choice == ModelComputeDevice.Gpu && status is ModelComputeStatus.OnGpu)
    return if (chosenPlace) where else listOf(modelComputeChoiceName(status.choice), where).joinToLine()
}

@Composable
internal fun modelComputeChoiceName(choice: ModelComputeDevice): String = stringResource(
    when (choice) {
        ModelComputeDevice.Automatic -> MR.strings.model_compute_automatic
        ModelComputeDevice.Gpu -> MR.strings.model_compute_gpu
        ModelComputeDevice.Cpu -> MR.strings.model_compute_cpu
    },
)

@Composable
internal fun gpuName(gpu: String?): String {
    val label = stringResource(MR.strings.model_compute_gpu)
    return gpu?.let { stringResource(MR.strings.name_value, label, it) } ?: label
}
