package app.katari.profiles.ui.switcher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.core.platform.currentPlatformContext
import app.katari.profiles.core.Profile
import app.katari.profiles.core.ProfileConstants
import app.katari.ui.di.LocalAppUiGraph

/** Leaving the open profile for [to] before it goes; [switch] is false when [to]'s unlock didn't happen. */
class ProfileSwitchAway(val to: Profile, val switch: suspend () -> Boolean)

/**
 * How Katari leaves the profile of [uuid] before it is archived or removed: to the default profile, which never goes.
 * Null while another profile is open.
 */
@Composable
fun profileSwitchAway(uuid: String): ProfileSwitchAway? {
    val context = currentPlatformContext()
    val graph = LocalAppUiGraph.current
    val profileManager = graph.profileManager
    val active by profileManager.activeProfile.collectAsState()
    val profiles by profileManager.profiles.collectAsState()
    if (active?.uuid != uuid) return null
    val to = profiles.firstOrNull { it.id == ProfileConstants.DEFAULT_PROFILE_ID } ?: return null
    return ProfileSwitchAway(to) {
        switchToProfile(
            context = context,
            profileManager = profileManager,
            profileUnlock = graph.profileUnlock,
            lock = graph.activeProfileLock,
            profile = to,
        )
    }
}
