@file:Suppress("RETURN_VALUE_NOT_USED")

package app.katari.showcase.capture

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import app.katari.showcase.capture.ShowcaseDevice.FLOATING_DOCK
import app.katari.showcase.capture.ShowcaseDevice.awaitGone
import app.katari.showcase.capture.ShowcaseDevice.device
import app.katari.showcase.capture.ShowcaseDevice.find
import app.katari.showcase.capture.ShowcaseDevice.restart
import app.katari.showcase.capture.ShowcaseDevice.scrollTo
import app.katari.showcase.capture.ShowcaseDevice.settle
import app.katari.showcase.capture.ShowcaseDevice.tap
import app.katari.showcase.capture.ShowcaseDevice.whileRedrawn
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import java.util.regex.Pattern

/** Restarts the app, which asks for a profile on every cold start once there is more than one, and picks [name]. */
internal fun openProfile(name: String) {
    restart()
    find(byText(MR.strings.profiles_choose_profile))
    tap(By.descStartsWith(name))
    find(homeTab(HomeTab.Library))
}

/** The home destinations, named as the app's home navigation tags them. */
internal enum class HomeTab { Library, Updates, Browse, Feeds, More, Translator }

/**
 * A home destination wherever it sits, in the dock or its menu, and whatever its label reads: the dock spells out only
 * the selected one's. A new selector every time, since UiAutomator's hasChild changes the one it is given.
 */
internal fun homeTab(tab: HomeTab): BySelector = By.res("home_tab_${tab.name.lowercase()}")

/**
 * Opens [tab], from the dock's menu if the profile's dock has no room for it. Tapping the tab already open does
 * something else, such as opening the library's filter sheet, so that one is left alone.
 */
internal fun openTab(tab: HomeTab) {
    find(By.res(ANY_HOME_TAB))
    val selected = whileRedrawn { device.findObject(homeTab(tab))?.hasObject(By.selected(true)) }
    if (selected == true) return
    if (selected == null) tap(By.res(HOME_DOCK_OVERFLOW))
    tap(homeTab(tab))
}

private val ANY_HOME_TAB: Pattern = Pattern.compile("home_tab_.+")
private const val HOME_DOCK_OVERFLOW = "home_tab_overflow"

/** The cover of [title] in a grid or row of covers, which names it only as a screen reader says it, never as text. */
internal fun cover(title: String): BySelector = By.desc(title)

/** Opens [title] from the library of the profile in use. */
internal fun openEntry(title: String) {
    openTab(HomeTab.Library)
    tap(cover(title))
    settle()
}

/** Opens [section] of the settings of the profile in use. */
internal fun openSettings(section: StringResource) {
    openTab(HomeTab.More)
    // Settings ends More's list, under the dock or below the screen, and taps scroll to it only after their wait.
    scrollTo(byText(MR.strings.label_settings))
    tap(byText(MR.strings.label_settings))
    // More lists some sections too, such as Data and storage, and stays on screen while Settings slides in over it. Its
    // dock shows whatever More's list is scrolled to, and Settings has none.
    awaitGone(By.res(FLOATING_DOCK))
    scrollTo(byText(section))
    tap(byText(section))
    settle()
}
