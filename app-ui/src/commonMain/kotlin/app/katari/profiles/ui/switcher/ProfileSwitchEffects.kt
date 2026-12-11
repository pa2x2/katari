package app.katari.profiles.ui.switcher

import app.katari.core.common.platform.PlatformFacility

/** What the platform does around a profile switch the user makes, besides making the profile active. */
@PlatformFacility
interface ProfileSwitchEffects {
    /** The profile the user switched to is now active. */
    fun switched()
}
