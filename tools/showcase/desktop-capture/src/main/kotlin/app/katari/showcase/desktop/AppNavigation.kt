package app.katari.showcase.desktop

import app.katari.showcase.desktop.driver.Desktop
import app.katari.showcase.desktop.driver.Selector
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.i18n.localized.stringResource
import javax.accessibility.AccessibleRole

/** Picks [name] on the profile screen the app opens with, as it has more than one profile. */
internal fun chooseProfile(name: String) {
    // A profile's button is named after it, followed by ", Active" for the one the app last used.
    Desktop.click(
        Selector("profile $name") {
            it.role == AccessibleRole.PUSH_BUTTON &&
                it.name?.substringBefore(", ") == name
        },
    )
    Desktop.find(Selector.tab(MR.strings.label_library))
}

internal fun openTab(name: StringResource) = Desktop.click(Selector.tab(name))

/** Opens [section] of the settings of the profile in use, from the sidebar a window this wide shows. */
internal fun openSettings(section: StringResource) {
    openTab(MR.strings.label_settings)
    val name = stringResource(section)
    // The sidebar names some sections too, such as Data and storage, as tabs of its own; the settings' row is wanted
    val row = Selector("settings row \"$name\"") { it.role != AccessibleRole.PAGE_TAB && name in it.texts }
    // Readers is the list's first row, so it is there to find before any scrolling
    Desktop.scrollDownTo(Selector.text(MR.strings.pref_category_readers), row)
    Desktop.click(row)
}

/**
 * Opens [title] from the library's grid, which the app starts on. Picking the Library tab again there would open the
 * library's filter sheet instead.
 */
internal fun openLibraryEntry(title: String) = Desktop.click(Selector.cover(title))

/** Opens [title] from [source]'s catalogue, which Browse lists on its Sources tab. */
internal fun openSourceEntry(source: String, title: String) {
    openTab(MR.strings.browse)
    Desktop.click(Selector.tab(MR.strings.label_sources))
    Desktop.click(Selector.text(source))
    Desktop.click(Selector.cover(title))
}
