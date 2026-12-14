package eu.kanade.presentation.more.settings.screen.appearance

import app.katari.core.common.platform.PlatformFacility
import eu.kanade.domain.ui.model.AppTheme

/** What the platform offers of the themes the user can pick. */
@PlatformFacility
interface AppThemeHost {
    /**
     * Whether colours taken from the system, such as the wallpaper's or the desktop's accent, [AppTheme.MONET], are
     * offered; the theme is hidden otherwise.
     */
    val isDynamicColorAvailable: Boolean
}
