package app.katari.model.compute.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.model.engine.compute.ModelComputeDevice
import app.katari.model.engine.compute.ModelComputeStatus
import app.katari.model.engine.compute.ModelComputeStatus.CpuReason
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.ChoiceRow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ModelComputeDialog(onDismissRequest: () -> Unit, model: ModelComputeViewModel = metroViewModel()) {
    val status by model.status.collectAsState()
    val gpu = when (val shown = status) {
        is ModelComputeStatus.Checking -> shown.gpu
        is ModelComputeStatus.OnGpu -> shown.gpu
        is ModelComputeStatus.OnCpu -> shown.gpu
        null -> null
    }
    val noGpu = (status as? ModelComputeStatus.OnCpu)?.reason == CpuReason.NoGpu
    val titles = ModelComputeDevice.entries.associateWith {
        if (it == ModelComputeDevice.Gpu) gpuName(gpu) else modelComputeChoiceName(it)
    }
    ChoiceDialog(
        title = stringResource(MR.strings.model_compute_title),
        options = ModelComputeDevice.entries,
        optionLabel = titles::getValue,
        onDismissRequest = onDismissRequest,
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onClick = onDismissRequest),
    ) { choice ->
        val selected = status?.choice == choice
        ChoiceRow(
            title = titles.getValue(choice),
            subtitle = stringResource(
                when (choice) {
                    ModelComputeDevice.Automatic -> MR.strings.model_compute_automatic_summary
                    ModelComputeDevice.Gpu ->
                        if (noGpu) MR.strings.model_compute_no_gpu else MR.strings.model_compute_gpu_summary
                    ModelComputeDevice.Cpu -> MR.strings.model_compute_cpu_summary
                },
            ),
            selected = selected,
            enabled = !(choice == ModelComputeDevice.Gpu && noGpu),
            // Choosing the current choice again still forgets what Automatic learned, so it checks the GPU again
            onClick = {
                model.choose(choice)
                onDismissRequest()
            },
        )
    }
}
