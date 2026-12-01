package app.katari.presentation.kit.sheet

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import kotlin.reflect.KClass

/**
 * The tab each kind of tabbed sheet showed last, by the enum its tabs are, so that someone who changes a library's
 * display and closes the sheet to look finds it on Display again rather than on Filter. It lasts while the app runs,
 * not across restarts, so a sheet left on a rarely used tab opens at its first one again after a while away. Sheets
 * whose tabs are the same enum share it, such as the comic and book readers' settings.
 */
private val shownTabs = mutableMapOf<KClass<*>, Enum<*>>()

/**
 * The pager over [tabs], a sheet of [kind]'s: it opens at [initialTab], such as the one a quick button stands for, and
 * otherwise at the tab of [kind] shown last. A sheet with one tab offers nothing to choose, so it leaves that alone.
 */
@Composable
internal fun <T : Enum<T>> rememberTabPagerState(kind: KClass<T>, tabs: List<T>, initialTab: T? = null): PagerState {
    val opening = initialTab ?: tabs.firstOrNull { it == shownTabs[kind] }
    val pagerState = rememberPagerState(initialPage = opening?.let(tabs::indexOf)?.coerceAtLeast(0) ?: 0) {
        tabs.size
    }
    val shown = tabs.getOrNull(pagerState.currentPage)
    SideEffect {
        if (shown != null && tabs.size > 1) shownTabs[kind] = shown
    }
    return pagerState
}
