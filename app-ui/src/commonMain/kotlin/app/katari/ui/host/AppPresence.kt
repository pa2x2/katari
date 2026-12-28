package app.katari.ui.host

import app.katari.core.common.platform.PlatformFacility
import kotlinx.coroutines.flow.Flow

/**
 * Whether the person has left the app rather than another of its screens or windows showing. It starts the clock of a
 * profile's "Lock when idle", and what loads as they arrive somewhere loads again when they are back.
 */
@PlatformFacility
interface AppPresence {
    val isAway: Flow<Boolean>
}
