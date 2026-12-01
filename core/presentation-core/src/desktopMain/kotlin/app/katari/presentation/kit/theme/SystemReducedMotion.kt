package app.katari.presentation.kit.theme

import kotlinx.coroutines.flow.StateFlow

/** The desktop's own preference for less motion, which the kit's decorative animations follow. */
interface SystemReducedMotion {
    /** Whether the desktop asks for less motion; false where it states no preference or can't be asked. */
    val prefersReducedMotion: StateFlow<Boolean>
}
