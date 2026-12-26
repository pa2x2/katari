package eu.kanade.presentation.more.settings.screen.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.files.DocumentAccess
import app.katari.presentation.kit.files.DocumentPickerRequest
import app.katari.presentation.kit.files.rememberDocumentPicker
import app.katari.ui.di.LocalAppUiGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.domain.storage.service.StorageLocationState
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource

/**
 * Returns what lets the person pick another storage location. A folder the app can't save in is refused, which keeps
 * the location from before.
 *
 * @param onRefused takes why the picked folder was refused, and null as one is accepted; null to show the reason as a
 * message on the screen.
 */
@Composable
fun rememberStorageLocationPicker(onRefused: ((reason: String?) -> Unit)? = null): () -> Unit {
    val graph = LocalAppUiGraph.current
    val context = currentPlatformContext()
    val messages = rememberScreenMessages()
    val scope = rememberCoroutineScope()

    val picker = rememberDocumentPicker(
        DocumentPickerRequest.OpenFolder(keepAccess = DocumentAccess.ReadWrite),
    ) { pick ->
        if (pick == null) return@rememberDocumentPicker
        // For some reason InkBook devices do not implement the SAF properly. Persistable URI grants do not work.
        // However, simply retrieving the URI and using it works fine for these devices. Access is not revoked after
        // the app is closed or the device is restarted.
        // This also holds for some Samsung devices. Thus, a grant that can't be kept is only reported, and the folder
        // is used anyway.
        if (!pick.accessKept) {
            messages.show(MR.strings.file_picker_uri_permission_unsupported, long = true)
        }

        scope.launch {
            // A document folder's state and name are its provider's to tell
            val (location, name) = withContext(Dispatchers.IO) {
                val location = graph.storageLocationPaths.locationOf(pick.uri)
                    ?.takeIf { graph.storageManager.stateOf(it) == StorageLocationState.Ready }
                location to graph.storageLocationPaths.nameOf(pick.uri)
            }
            if (location == null) {
                val reason = context.stringResource(MR.strings.storage_location_refused, name)
                if (onRefused != null) onRefused(reason) else messages.show(reason, long = true)
            } else {
                graph.storagePreferences.baseStorageDirectory.set(location)
                onRefused?.invoke(null)
            }
        }
    }
    return {
        if (!picker.launch()) messages.show(MR.strings.file_picker_error)
    }
}
