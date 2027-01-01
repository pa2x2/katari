package tachiyomi.i18n.locale

import java.text.DecimalFormatSymbols
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Whether the app's own texts run right to left for someone whose system is in [locale]. Its screens are mirrored by
 * this rather than by the system's language: someone with a Hebrew system who gets the app in English gets it laid out
 * as English is.
 */
fun textsRunRightToLeft(locale: Locale = Locale.getDefault()): Boolean = facts(locale).textsRunRightToLeft

/**
 * The locale numbers and dates are written in, for every formatter that takes one. Its digits are 1, 2, 3 in every
 * language, so that an Arabic screen doesn't mix them with ١, ٢, ٣: which of the two a formatter writes by itself
 * differs between them. Where the system's language runs right to left and the app isn't in it, dates are in English
 * like the texts around them, which they would otherwise cut up.
 */
fun formatLocale(locale: Locale = Locale.getDefault()): Locale = facts(locale).format

/** What stands between the names of a list: Arabic letters have a comma of their own. */
internal fun listComma(): String = facts(Locale.getDefault()).listComma

private class LocaleFacts(val textsRunRightToLeft: Boolean, val listComma: String, val format: Locale)

private val knownLocales = ConcurrentHashMap<Locale, LocaleFacts>()

private fun facts(locale: Locale): LocaleFacts = knownLocales.getOrPut(locale) {
    val inApp = appLocaleFor(locale) != null
    val readable = if (locale.runsRightToLeft && !inApp) {
        Locale.Builder().setLanguage("en").setRegion(locale.country).build()
    } else {
        locale
    }
    LocaleFacts(
        textsRunRightToLeft = inApp && locale.runsRightToLeft,
        listComma = if (inApp && locale.isInArabicLetters) "، " else ", ",
        format = readable.withLatinDigits(),
    )
}

/** Read from how the language writes its own name, as Java and Android share no list of scripts. */
private val Locale.runsRightToLeft: Boolean
    get() = getDisplayLanguage(this).any(Char::isRightToLeftLetter)

private val Locale.isInArabicLetters: Boolean
    get() = getDisplayLanguage(this).any { it.direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC }

private fun Locale.withLatinDigits(): Locale =
    if (DecimalFormatSymbols.getInstance(this).zeroDigit == '0') {
        this
    } else {
        Locale.Builder().setLocale(this).setUnicodeLocaleKeyword("nu", "latn").build()
    }

internal fun Char.isRightToLeftLetter(): Boolean = when (direction) {
    Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> true
    else -> false
}

internal fun Char.isLeftToRightLetter(): Boolean = direction == Character.DIRECTIONALITY_LEFT_TO_RIGHT

/** Java's answer, since Kotlin's `directionality` throws on the marks that set a part of a text apart. */
private val Char.direction: Byte
    get() = Character.getDirectionality(this)
