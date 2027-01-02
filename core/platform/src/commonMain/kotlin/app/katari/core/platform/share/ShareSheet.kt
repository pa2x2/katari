package app.katari.core.platform.share

import app.katari.core.common.platform.OptionalPlatformFacility
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.picture.ExportedPicture

/** The system's sheet for handing something to another app the user picks there. Without one, Share isn't offered. */
@OptionalPlatformFacility
interface ShareSheet {
    /** Opens the sheet for [url]; the implementation reports a failure to open it. */
    fun shareLink(context: PlatformContext, url: String)

    /** Opens the sheet for [text]; the implementation reports a failure to open it. */
    fun shareText(context: PlatformContext, text: String)

    /**
     * Opens the sheet for [picture], with [message], when given, saying what it is. Throws when the picture can't be
     * read or handed over, for the caller to report.
     */
    suspend fun sharePicture(context: PlatformContext, picture: ExportedPicture, message: String? = null)
}
