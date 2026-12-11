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
 * was opened from, so the switcher opens beside it; the dock's Profiles button uses [dockAnchor], which the dock marks,
 * so the switcher opened from that destination (by click or shortcut) opens there. [select] switches to a profile,
 * asking to unlock it first where it's locked, and [manage] opens profile management.
 */
@Immutable
class ProfileSwitcher(
    val activeProfile: Profile,
    /** The visible profiles, which leave out [activeProfile] when it was archived on another device. */
    val profiles: List<Profile>,
    val dockAnchor: PopoverAnchor,
    val open: (from: PopoverAnchor?) -> Unit,
    val isLocked: (Profile) -> Boolean,
    val select: (Profile) -> Unit,
    val manage: () -> Unit,
) {
    val canSwitch: Boolean get() = profiles.any { it.id != activeProfile.id }
}

val LocalProfileSwitcher: ProvidableCompositionLocal<ProfileSwitcher?> = compositionLocalOf { null }
