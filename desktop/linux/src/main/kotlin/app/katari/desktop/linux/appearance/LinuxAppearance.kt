package app.katari.desktop.linux.appearance

import app.katari.core.platform.time.SystemClockFormat
import app.katari.desktop.system.SystemAppearance
import app.katari.presentation.kit.theme.SystemAccentColor
import app.katari.presentation.kit.theme.SystemColorScheme
import app.katari.presentation.kit.theme.SystemInterfaceFont
import app.katari.presentation.kit.theme.SystemReducedMotion
import kotlinx.coroutines.CoroutineScope

internal class LinuxAppearance(scope: CoroutineScope) : SystemAppearance {
    // One for them all, as one monitor follows every setting
    private val settings by lazy { PortalSettings(scope) }

    override val colorScheme: SystemColorScheme by lazy { PortalColorScheme(settings, scope) }
    override val accentColor: SystemAccentColor by lazy { PortalAccentColor(settings, scope) }
    override val reducedMotion: SystemReducedMotion by lazy { PortalReducedMotion(settings, scope) }
    override val interfaceFont: SystemInterfaceFont by lazy { FontconfigInterfaceFont() }
    override val clockFormat: SystemClockFormat by lazy { PortalClockFormat(settings) }
}
