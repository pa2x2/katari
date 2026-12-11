package app.katari.desktop.profile

import app.katari.profiles.ui.switcher.ProfileSwitchEffects
import dev.zacsweers.metro.Inject

/**
 * Desktop has no platform theme to set on a switch as Android sets AppCompat's night mode: a window's only theming is
 * the kit theme, which follows the active profile's UI preferences.
 */
@Inject
class DesktopProfileSwitchEffects : ProfileSwitchEffects {
    override fun switched() = Unit
}
