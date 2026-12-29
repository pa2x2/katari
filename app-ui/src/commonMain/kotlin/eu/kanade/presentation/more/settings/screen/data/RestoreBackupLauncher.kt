package eu.kanade.presentation.more.settings.screen.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.files.DocumentAccess
import app.katari.presentation.kit.files.DocumentPickerRequest
import app.katari.presentation.kit.files.rememberDocumentPicker
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.screen.data.restoresource.RestoreSourcesScreen
import kotlinx.coroutines.launch
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.i18n.*

/**
 * Starts a backup restore: opens Restore backup, where the person picks a file or a destination's backup, unless a
 * restore is already running.
 */
@Composable
fun rememberRestoreBackupLauncher(): () -> Unit {
    val graph = LocalAppUiGraph.current
    val backupRestoreRunner = remember(graph) { graph.backupRestoreRunner }
    val messages = rememberScreenMessages()
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()

    return {
        scope.launch {
            if (!backupRestoreRunner.isRunning()) {
                navigator.push(RestoreSourcesScreen())
            } else {
                messages.show(MR.strings.restore_in_progress)
            }
        }
    }
}

/** Whether the device has a picker to choose a backup file with, which TVs mostly don't. */
@Composable
fun canChooseBackupFile(): Boolean = rememberBackupFilePicker(mimeType = "*/*") {} != null

/**
 * Asks for a backup file through the system document picker; null on a device without one. [onResult] receives null
 * when nothing was picked.
 */
@Composable
fun rememberBackupFilePicker(mimeType: String, onResult: (DocumentUri?) -> Unit): (() -> Unit)? {
    val messages = rememberScreenMessages()
    // The restore reads the file later, possibly after the picker's temporary grant is gone. Android providers that
    // can't persist grants throw, and the temporary grant still serves an immediate restore.
    val picker = rememberDocumentPicker(
        DocumentPickerRequest.OpenDocument(listOf(mimeType), keepAccess = DocumentAccess.Read),
    ) { pick ->
        onResult(pick?.uri)
    }

    if (!picker.isAvailable) return null
    return {
        if (!picker.launch()) {
            messages.show(MR.strings.file_picker_error)
        }
    }
}
