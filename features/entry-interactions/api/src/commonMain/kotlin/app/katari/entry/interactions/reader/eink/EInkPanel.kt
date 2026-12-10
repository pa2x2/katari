package app.katari.entry.interactions.reader.eink

import androidx.compose.runtime.Composable
import app.katari.core.common.platform.PlatformFacility

/**
 * The e-ink panel the app may be shown on. Only Android runs on e-ink screens; where the platform doesn't, the e-ink
 * screen switch isn't offered and the readers ignore its value, such as one restored from another device's backup.
 */
@PlatformFacility
interface EInkPanel {
    /** Whether the platform runs on e-ink screens, which offers the switch for saying this one is. */
    val offered: Boolean

    /**
     * The device's own full refresh of the panel the window it is composed in shows on, which clears the ghosting
     * earlier pages left. Null where the device offers apps none, and readers paint a flash instead; whether it is null
     * depends on the device alone, not on the window.
     */
    @Composable
    fun fullRefresh(): (() -> Unit)?
}
