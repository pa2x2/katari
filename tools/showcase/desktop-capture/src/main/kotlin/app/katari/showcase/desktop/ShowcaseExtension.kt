package app.katari.showcase.desktop

import app.katari.showcase.desktop.driver.Desktop
import app.katari.showcase.desktop.driver.Selector
import tachiyomi.i18n.*

/**
 * Trusts the showcase extension, which the pipeline put where the app keeps installed extensions; the app loads an
 * extension it didn't install itself only once trusted.
 */
internal fun trustShowcaseExtension() {
    openTab(MR.strings.browse)
    Desktop.click(Selector.tab(MR.strings.label_extensions))
    Desktop.click(Selector.description(MR.strings.ext_trust))
    // The dialog's button shows the word; the row's button above only has it as its description.
    Desktop.click(Selector.text(MR.strings.ext_trust))
    Desktop.find(Selector.text(MR.strings.extensions_installed))
}
