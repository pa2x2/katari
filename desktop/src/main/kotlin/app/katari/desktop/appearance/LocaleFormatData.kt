package app.katari.desktop.appearance

import com.ibm.icu.text.PluralRules
import com.ibm.icu.util.ULocale
import eu.kanade.domain.ui.bestDateTimePattern
import tachiyomi.i18n.locale.formatLocale

/**
 * ICU's date patterns and plural rules for the app's language, which Android loads into every app's process before the
 * app starts. Here ICU loads them as they are first used, on the window thread, by the first screen that shows a date
 * or a count, whose opening they hold back by some 30 ms; [load] has them ready before then.
 */
internal object LocaleFormatData {
    fun load() {
        val locale = formatLocale()
        val _ = bestDateTimePattern(locale, "yMMMd")
        PluralRules.forLocale(ULocale.forLocale(locale))
    }
}
