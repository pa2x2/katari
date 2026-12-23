package eu.kanade.presentation.more.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import cafe.adriel.voyager.core.screen.Screen

/**
 * A row to point out on a settings page, such as the one a search result leads to. Every request is a new one, so
 * asking for the same row again points it out again.
 *
 * @param title the title of the row or group on [page].
 */
class SettingsHighlight(val page: Screen, val title: String)

/** The highlight asked for in one Settings, which waits until its page has taken it. */
class SettingsHighlights(initial: SettingsHighlight?) {
    private var waiting by mutableStateOf(initial)

    fun request(highlight: SettingsHighlight) {
        waiting = highlight
    }

    /** The highlights of [page] alone: beside the settings list another page can still show when one is asked for. */
    inner class OfPage(private val page: Screen) {
        val waiting: SettingsHighlight?
            get() = this@SettingsHighlights.waiting?.takeIf { it.page.key == page.key }

        /** Forgets [highlight], so returning to the page doesn't point the row out again. */
        fun taken(highlight: SettingsHighlight) {
            if (this@SettingsHighlights.waiting === highlight) this@SettingsHighlights.waiting = null
        }
    }
}

internal val LocalSettingsHighlights = staticCompositionLocalOf<SettingsHighlights> {
    error("Settings are searched only inside Settings")
}

/** The highlights of the settings page around; null where preferences show outside Settings. */
internal val LocalPageHighlights = staticCompositionLocalOf<SettingsHighlights.OfPage?> { null }

/**
 * The row to point out on the settings page around, or null. A page that already shows takes a new one as soon as it is
 * asked for. [scrollTo] brings the row of a title into view.
 */
@Composable
internal fun rememberPageHighlight(scrollTo: suspend (title: String) -> Unit): SettingsHighlight? {
    val pageHighlights = LocalPageHighlights.current ?: return null
    val waiting = pageHighlights.waiting
    var shown by remember { mutableStateOf(waiting) }
    LaunchedEffect(waiting) {
        if (waiting == null) return@LaunchedEffect
        shown = waiting
        scrollTo(waiting.title)
        pageHighlights.taken(waiting)
    }
    return shown
}
