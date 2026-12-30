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
 * @param group the title of the group the row is in, which tells apart rows of one name, such as those the comic
 * reader's paged and long strip modes both have; null points out whatever has the title.
 */
class SettingsHighlight(val page: Screen, val title: String, val group: String? = null) {
    fun pointsOut(title: String, group: String?): Boolean =
        this.title == title && (this.group == null || this.group == group)
}

/** The highlight asked for in one Settings, which waits until its page has taken it. */
class SettingsHighlights(initial: SettingsHighlight?) {
    private var waiting by mutableStateOf(initial)

    fun request(highlight: SettingsHighlight) {
        waiting = highlight
    }

    /** The highlights of [page] alone: beside the settings list another page can still show when one is asked for. */
    inner class OfPage(val page: Screen) {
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
 * asked for. [scrollTo] brings its row into view.
 */
@Composable
internal fun rememberPageHighlight(scrollTo: suspend (SettingsHighlight) -> Unit): SettingsHighlight? {
    val pageHighlights = LocalPageHighlights.current ?: return null
    val waiting = pageHighlights.waiting
    var shown by remember { mutableStateOf(waiting) }
    LaunchedEffect(waiting) {
        if (waiting == null) return@LaunchedEffect
        shown = waiting
        scrollTo(waiting)
        pageHighlights.taken(waiting)
    }
    return shown
}
