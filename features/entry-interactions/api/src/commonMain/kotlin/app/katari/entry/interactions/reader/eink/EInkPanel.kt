package app.katari.entry.interactions.reader.eink

import androidx.compose.runtime.Composable
import app.katari.core.common.platform.OptionalPlatformFacility

/**
 * The e-ink panel the app may be shown on, on a platform that runs on e-ink screens, where a switch says that this one
 * is. On any other the switch isn't offered and the readers ignore its value, such as one restored from another device's
 * backup.
 */
@OptionalPlatformFacility
interface EInkPanel {
    /**
     * The device's own full refresh of the panel the window it is composed in shows on, which clears the ghosting
     * earlier pages left. Null where the device offers apps none, and readers paint a flash instead; whether it is null
     * depends on the device alone, not on the window.
     */
    @Composable
    fun fullRefresh(): (() -> Unit)?
}
