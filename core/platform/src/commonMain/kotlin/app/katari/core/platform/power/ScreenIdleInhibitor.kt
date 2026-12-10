package app.katari.core.platform.power

import app.katari.core.common.platform.PlatformFacility
import app.katari.core.platform.PlatformContext

/**
 * Keeps the screen from turning off or locking while nobody touches the device, as a video playing or a page being
 * read in a visible window needs. Where the system offers no way to, the screen locks as it otherwise would.
 */
@PlatformFacility
interface ScreenIdleInhibitor {
    /**
     * Keeps the screen awake for [window] until the returned hold is closed; holds on one window add up, so the screen
     * is let go of once the last is closed. [reason] is what systems that list who keeps the screen awake show.
     * Returns at once; closing a hold more than once does nothing.
     */
    fun keepAwake(window: PlatformContext, reason: String): AutoCloseable
}
