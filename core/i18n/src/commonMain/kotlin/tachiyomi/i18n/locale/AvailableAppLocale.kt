package tachiyomi.i18n.locale

import app.katari.core.platform.locale.AppLocaleStore
import tachiyomi.i18n.AppLocaleTags
import java.util.Locale

/**
 * [wanted] when the app has strings for it, those of its language without a region included. Otherwise the same
 * language as another region writes it, such as Brazilian Portuguese for Portuguese, which Android falls back to by
 * itself and Java doesn't. Null when the app isn't in that language at all.
 */
fun appLocaleFor(wanted: Locale): Locale? {
    val sameLanguage = AppLocaleTags.map(Locale::forLanguageTag).filter { it.language == wanted.language }
    val hasStrings = sameLanguage.any { it.country.isEmpty() || it.country == wanted.country }
    return if (hasStrings) wanted else sameLanguage.firstOrNull()
}

/**
 * Replaces a picked language the app no longer has with what [appLocaleFor] finds for it, or else the system's. Left
 * as it was, the app would write dates and numbers in that language among texts in another.
 */
fun AppLocaleStore.replaceRemovedPick() {
    val picked = picked?.let(Locale::forLanguageTag) ?: return
    val available = appLocaleFor(picked)
    if (available != picked) set(available?.toLanguageTag())
}
