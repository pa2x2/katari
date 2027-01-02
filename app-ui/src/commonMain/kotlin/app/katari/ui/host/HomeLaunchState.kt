package app.katari.ui.host

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How far the app's launch has come in a window: [HomeHost] opens a profile, then runs the launch on the first start of
 * the window's navigator, and not again when the navigator starts for another profile. A window recreated with its
 * saved state, such as an Android activity after a configuration change, passes back the [isCompleted] it saved.
 */
class HomeLaunchState(isCompleted: Boolean = false) {
    var isCompleted: Boolean = isCompleted
        internal set

    private val profileOpen = MutableStateFlow(isCompleted)

    /** Whether the window shows a profile's screens, held locked or not, rather than the profile picker before them. */
    val isProfileOpen: StateFlow<Boolean> = profileOpen.asStateFlow()

    internal fun profileOpened() {
        profileOpen.value = true
    }
}
