package app.katari.core.platform.picture

import app.katari.core.common.platform.PlatformFacility

/**
 * Keeps a picture outside the app, in the user's pictures folder or on the clipboard. Each call throws when the picture
 * can't be read or written, for the caller to report.
 */
@PlatformFacility
interface PictureExport {
    /** False where the user has no pictures folder; there is then nothing to [save] into. */
    val offersSaving: Boolean

    /**
     * Saves [picture] as it is into the app's folder in the pictures folder, or into [folder] inside it, in place of a
     * saved one of the same name. Where the system keeps notifications of such things, [notifies] leaves one that opens
     * the picture, or that says why it wasn't saved.
     */
    suspend fun save(picture: ExportedPicture, folder: String? = null, notifies: Boolean)

    /** Puts [picture] on the clipboard. */
    suspend fun copy(picture: ExportedPicture)
}
