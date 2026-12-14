package app.katari.desktop.appearance

import app.katari.presentation.kit.theme.SystemAccentColor
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.more.settings.screen.appearance.AppThemeHost

/**
 * Desktop takes the Dynamic theme's colours from the desktop's accent colour, so the theme is offered only while the
 * desktop publishes one.
 */
@Inject
class DesktopAppThemeHost(private val accentColor: SystemAccentColor) : AppThemeHost {
    override val isDynamicColorAvailable: Boolean
        get() = accentColor.accentArgb.value != null
}
