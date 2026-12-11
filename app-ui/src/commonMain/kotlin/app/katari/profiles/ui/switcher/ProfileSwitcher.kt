package app.katari.profiles.ui.switcher

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import app.katari.presentation.kit.sheet.PopoverAnchor
import app.katari.profiles.core.Profile

/**
 * How profile UI on the home screen reaches the active profile and the profile switcher. [LocalProfileSwitcher] is null
 * outside the home screen. With a single visible profile there is nothing to switch to ([canSwitch] is false): only
 * the sidebar's foot shows the profile then, and other profile UI is absent. [open] takes the anchor of the button it
 * was opened from, so the switcher opens beside it; the Profiles destination uses [dockAnchor], which the dock's
 * Profiles button marks, or the profile at the sidebar's foot where a wide window shows the sidebar, so the switcher
 * opened from that destination (by click or shortcut) opens there. [select] switches to a profile,
 * asking to unlock it first where it's locked, and [manage] opens profile management.
 */
@Immutable
class ProfileSwitcher(
    val activeProfile: Profile,
    /** The visible profiles, which leave out [activeProfile] when it was archived on another device. */
    val profiles: List<Profile>,
    val dockAnchor: PopoverAnchor,
    private val openSwitcher: (from: PopoverAnchor?) -> Unit,
    val isLocked: (Profile) -> Boolean,
    val select: (Profile) -> Unit,
    val manage: () -> Unit,
) {
    val canSwitch: Boolean get() = profiles.any { it.id != activeProfile.id }

    // Stays closed with nothing to switch to, so the switcher can't open later on its own once a profile arrives
    fun open(from: PopoverAnchor?) {
        if (canSwitch) openSwitcher(from)
    }
}

val LocalProfileSwitcher: ProvidableCompositionLocal<ProfileSwitcher?> = compositionLocalOf { null }
