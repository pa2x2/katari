package app.katari.android.eink

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import app.katari.entry.interactions.reader.eink.EInkPanel
import dev.zacsweers.metro.Inject

/** E-ink readers run Android, and some of their builds let apps ask for a full refresh ([EInkPanelRefreshHook]). */
@Inject
class AndroidEInkPanel : EInkPanel {
    override val offered: Boolean = true

    @Composable
    override fun fullRefresh(): (() -> Unit)? {
        val hook = EInkPanelRefreshHook.device ?: return null
        val window = LocalView.current.rootView
        return remember(hook, window) { { hook.refreshSafely(window) } }
    }
}
