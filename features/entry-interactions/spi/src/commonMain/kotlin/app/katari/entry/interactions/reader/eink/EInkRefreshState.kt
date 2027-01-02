package app.katari.entry.interactions.reader.eink

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import tachiyomi.presentation.core.util.collectAsState

/**
 * Counts a reader's page turns while the e-ink screen switch is on, where the platform has a [panel], and asks [EInkRefreshHost]
 * for a refresh every [ReaderEInkPreferences.refreshInterval] of them. A reader reports a turn once it has settled: a
 * spread is one turn, and a drag that leaves the page where it was is none.
 */
@Stable
class EInkRefreshState(val preferences: ReaderEInkPreferences, val panel: EInkPanel?) {
    private var turnsSinceRefresh = 0

    /** Refreshes asked for so far; each new one starts a refresh. */
    internal var refreshes by mutableIntStateOf(0)
        private set

    /** Whether the reader shows on an e-ink screen: the switch is on, where the platform has an e-ink panel. */
    val screenOn: Boolean get() = panel != null && preferences.screen.get()

    fun onPageTurned() {
        if (!screenOn) return
        turnsSinceRefresh++
        if (turnsSinceRefresh >= preferences.refreshInterval.get()) {
            turnsSinceRefresh = 0
            refreshes++
        }
    }
}

/** [EInkRefreshState.screenOn], followed as the switch changes. */
@Composable
fun EInkRefreshState.collectScreenOn(): Boolean {
    val screen by preferences.screen.collectAsState()
    return panel != null && screen
}
