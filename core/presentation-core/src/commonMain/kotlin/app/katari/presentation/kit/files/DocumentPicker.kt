package app.katari.presentation.kit.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import app.katari.core.common.platform.PlatformFacility

/** Opens the platform's picker for one [DocumentPickerRequest]; get one from [rememberDocumentPicker]. */
@Stable
@PlatformFacility
interface DocumentPicker {
    /** Whether the device has this picker, which TVs mostly don't. Leave out what would only open it where it hasn't. */
    val isAvailable: Boolean

    /**
     * Opens the picker, with [suggestedName] as the new document's name for [DocumentPickerRequest.CreateDocument];
     * other requests ignore it.
     *
     * @return false when no picker could be opened, such as with the document picker app turned off.
     */
    fun launch(suggestedName: String? = null): Boolean
}

/**
 * The system's picker for a file or folder, such as a backup to restore or the folder downloads go in. [onResult]
 * receives null when the user picked nothing.
 */
@Composable
expect fun rememberDocumentPicker(
    request: DocumentPickerRequest,
    onResult: (DocumentPick?) -> Unit,
): DocumentPicker
