package app.katari.enhancement.ui.user

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.enhancement.api.user.UserUpscalerFile
import app.katari.enhancement.api.user.UserUpscalers
import app.katari.presentation.kit.feedback.ScreenMessages
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.files.DocumentPicker
import app.katari.presentation.kit.files.DocumentPickerRequest
import app.katari.presentation.kit.files.rememberDocumentPicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.core.common.storage.openInputStream
import tachiyomi.i18n.*

/**
 * Adds the upscaler files the user picks: a checkpoint or a `.glsl` shader as soon as it is picked, an ncnn model's
 * `.param` once the `.bin` that [UserUpscalerPickerDialogs] asks for next is picked too. Host those dialogs wherever
 * the picker is.
 */
@Stable
class UserUpscalerPicker internal constructor(
    internal val upscalers: UserUpscalers,
    private val messages: ScreenMessages,
    private val modelFile: DocumentPicker,
    private val weightsFile: DocumentPicker,
    graph: MutableState<PickedGraph?>,
    askingWeights: MutableState<Boolean>,
) {
    /** The `.param` picked first, kept until its `.bin` is picked or the user stops. */
    internal var graph by graph
    internal var askingWeights by askingWeights

    /** Asks for the files; null on a device without a file picker. */
    val launch: (() -> Unit)? = if (modelFile.isAvailable) {
        { if (!modelFile.launch()) messages.show(MR.strings.file_picker_error) }
    } else {
        null
    }

    internal fun chooseWeights() {
        askingWeights = false
        if (!weightsFile.launch()) {
            graph = null
            messages.show(MR.strings.file_picker_error)
        }
    }

    internal fun stop() {
        askingWeights = false
        graph = null
    }
}

internal data class PickedGraph(val uri: String, val name: String) : java.io.Serializable

@Composable
fun rememberUserUpscalerPicker(upscalers: UserUpscalers, files: StorageFileResolver): UserUpscalerPicker {
    val scope = rememberCoroutineScope()
    val messages = rememberScreenMessages()
    val graph = rememberSaveable { mutableStateOf<PickedGraph?>(null) }
    val askingWeights = rememberSaveable { mutableStateOf(false) }
    val weightsFile = rememberDocumentPicker(ANY_FILE) { pick ->
        val picked = graph.value ?: return@rememberDocumentPicker
        graph.value = null
        if (pick == null) return@rememberDocumentPicker
        scope.launch(Dispatchers.IO) {
            val graphFile = files.modelFile(picked.uri) ?: return@launch
            val weights = files.modelFile(pick.uri.value) ?: return@launch
            upscalers.addNcnn(graphFile, weights)
        }
    }
    val modelFile = rememberDocumentPicker(ANY_FILE) { pick ->
        if (pick == null) return@rememberDocumentPicker
        scope.launch(Dispatchers.IO) {
            val file = files.modelFile(pick.uri.value) ?: return@launch
            when {
                file.name.endsWith(GRAPH_EXTENSION, ignoreCase = true) -> {
                    graph.value = PickedGraph(pick.uri.value, file.name)
                    askingWeights.value = true
                }
                file.name.endsWith(SHADER_EXTENSION, ignoreCase = true) -> upscalers.addShader(file)
                else -> upscalers.addCheckpoint(file)
            }
        }
    }
    return remember(upscalers, messages, modelFile, weightsFile) {
        UserUpscalerPicker(upscalers, messages, modelFile, weightsFile, graph, askingWeights)
    }
}

// Reads the name over IPC on Android, so callers stay off the main thread
private fun StorageFileResolver.modelFile(uri: String): UserUpscalerFile? {
    val file = fromUri(uri) ?: return null
    return UserUpscalerFile(name = file.name ?: uri.substringAfterLast('/'), open = file::openInputStream)
}

// Model files have no registered type, so any file can be picked and the library tells what it is
private val ANY_FILE = DocumentPickerRequest.OpenDocument(listOf("*/*"))

private const val GRAPH_EXTENSION = ".param"
private const val SHADER_EXTENSION = ".glsl"
