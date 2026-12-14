package app.katari.model.compute.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.presentation.kit.feedback.LocalAppMessages
import app.katari.presentation.kit.feedback.MessageAction
import dev.zacsweers.metrox.viewmodel.metroViewModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tells, once, on the start after a GPU run crashed the app, that Automatic now runs on-device models on the CPU, with
 * Change opening [ModelComputeDialog].
 */
@Composable
fun ModelGpuCrashMessage(model: ModelComputeViewModel = metroViewModel()) {
    val messages = LocalAppMessages.current
    var choosing by rememberSaveable { mutableStateOf(false) }
    val text = stringResource(MR.strings.model_compute_gpu_crashed_message)
    val change = stringResource(MR.strings.action_change)
    LaunchedEffect(model) {
        if (model.takeCrashFallback()) {
            messages.show(text, long = true, action = MessageAction(change) { choosing = true })
        }
    }
    if (choosing) ModelComputeDialog(onDismissRequest = { choosing = false }, model = model)
}
