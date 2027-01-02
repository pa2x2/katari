package app.katari.desktop.system

import app.katari.core.platform.time.SystemClockFormat
import app.katari.presentation.kit.theme.SystemAccentColor
import app.katari.presentation.kit.theme.SystemColorScheme
import app.katari.presentation.kit.theme.SystemInterfaceFont
import app.katari.presentation.kit.theme.SystemReducedMotion

/**
 * How the desktop is set to look. Each is asked of the system once it is first read, which may block for a moment, and
 * followed from then on.
 */
interface SystemAppearance {
    val colorScheme: SystemColorScheme
    val accentColor: SystemAccentColor
    val reducedMotion: SystemReducedMotion
    val interfaceFont: SystemInterfaceFont
    val clockFormat: SystemClockFormat
}
