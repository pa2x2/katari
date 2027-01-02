package eu.kanade.tachiyomi.extension.platform

import android.content.Context
import app.katari.core.common.platform.PlatformFacility
import app.katari.core.platform.PlatformContext

/** The Android contexts extensions' code builds what it shows with. */
@PlatformFacility
fun interface ExtensionContexts {
    /** The one for what is shown in [context]: an activity, so a dialog the extension opens from it finds its window. */
    fun shownIn(context: PlatformContext): Context
}
