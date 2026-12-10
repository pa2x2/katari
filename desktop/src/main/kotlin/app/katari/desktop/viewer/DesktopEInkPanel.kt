package app.katari.desktop.viewer

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.reader.eink.EInkPanel
import dev.zacsweers.metro.Inject

/** The desktop has no e-ink panel for the app to refresh: an e-ink monitor refreshes itself. */
@Inject
class DesktopEInkPanel : EInkPanel {
    override val offered: Boolean = false

    @Composable
    override fun fullRefresh(): (() -> Unit)? = null
}
