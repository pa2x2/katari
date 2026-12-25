package eu.kanade.tachiyomi.ui.browse.source.preferences

import app.katari.core.common.platform.PlatformFacility
import app.katari.core.platform.PlatformContext
import eu.kanade.presentation.util.Screen

/**
 * A source's own settings, which its extension builds: pushed as [screen] by the app's screens, such as its catalogue,
 * and [open]ed over readers and players.
 */
@PlatformFacility
interface SourcePreferencesDestination {
    /**
     * False where the app can't show [sourceId]'s settings, such as for a source that has none; what would open them
     * is then hidden.
     */
    fun isAvailable(sourceId: Long): Boolean

    /** Only called while [isAvailable]. */
    fun screen(sourceId: Long): Screen = SourcePreferencesScreen(sourceId)

    /** Opens the settings over the screen [context] belongs to. Only called while [isAvailable]. */
    fun open(context: PlatformContext, sourceId: Long)
}
