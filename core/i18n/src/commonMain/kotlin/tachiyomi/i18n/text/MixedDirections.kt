package tachiyomi.i18n.text

import tachiyomi.i18n.locale.isLeftToRightLetter
import tachiyomi.i18n.locale.isRightToLeftLetter
import tachiyomi.i18n.locale.listComma
import tachiyomi.i18n.locale.textsRunRightToLeft

/**
 * [this] kept in one piece among the words around it. Without that, an English title in an Arabic sentence pulls the
 * number or the full stop after it over to its other side, and so does an Arabic one in an English sentence.
 */
fun String.setApart(): String =
    if (isNotEmpty() && (textsRunRightToLeft() || any(Char::isRightToLeftLetter))) {
        // Not the mark that leaves the direction to the text: a text made of parts that are set apart themselves has
        // no letter of its own to take it from, and would run left to right
        val start = if (runsRightToLeft(textsRunRightToLeft())) RIGHT_TO_LEFT_ISOLATE else LEFT_TO_RIGHT_ISOLATE
        "$start$this$POP_ISOLATE"
    } else {
        this
    }

/**
 * These parts as one line, such as "Chapter 3 · 12 pages", in the order the app's language is read in whatever
 * language each part is in. Lines of parts are made with this rather than `joinToString`.
 */
fun Iterable<String>.joinToLine(separator: String = " · "): String {
    val parts = toList()
    return parts.singleOrNull() ?: parts.joinToString(separator, transform = String::setApart)
}

/** Those of [parts] that there are, as [joinToLine] of a list writes them. */
fun joinToLine(vararg parts: String?): String = parts.filterNotNull().joinToLine()

/** These as what follows what, such as "Source → Category". */
fun Iterable<String>.joinToSteps(): String = joinToLine(if (textsRunRightToLeft()) " ← " else " → ")

/** These names as a list, such as "Japanese, Korean", with the comma of the app's language. */
fun Iterable<String>.joinToNames(): String = joinToLine(listComma())

/** This name with the comma of [joinToNames] after it, for a list whose names are each a text of their own. */
fun String.withNameComma(): String = setApart() + listComma().trimEnd()

/** [amount], which starts with a figure, such as "20 s", with its [sign] before the figure in every language. */
fun withSign(sign: Char, amount: String): String =
    if (textsRunRightToLeft()) "$RIGHT_TO_LEFT_MARK$LEFT_TO_RIGHT_MARK$sign$amount" else "$sign$amount"

/**
 * Whether this text, shown by itself, runs right to left. Its first letter decides, past any parts [setApart]. A line
 * of nothing but such parts runs as the layout does, [inRightToLeftLayout] or not, and a figure without any letters,
 * such as "+3" or "1:02 / 24:00", left to right everywhere: an Arabic screen would otherwise show "3+".
 */
fun CharSequence.runsRightToLeft(inRightToLeftLayout: Boolean): Boolean {
    var depth = 0
    var hasParts = false
    for (char in this) {
        when {
            char in LEFT_TO_RIGHT_ISOLATE..FIRST_STRONG_ISOLATE -> {
                depth++
                hasParts = true
            }
            char == POP_ISOLATE -> depth = maxOf(depth - 1, 0)
            depth > 0 -> Unit
            char.isRightToLeftLetter() -> return true
            char.isLeftToRightLetter() -> return false
        }
    }
    return hasParts && inRightToLeftLayout
}

internal const val RIGHT_TO_LEFT_MARK = '\u200F'
private const val LEFT_TO_RIGHT_MARK = '\u200E'
private const val LEFT_TO_RIGHT_ISOLATE = '\u2066'
private const val RIGHT_TO_LEFT_ISOLATE = '\u2067'
private const val FIRST_STRONG_ISOLATE = '\u2068'
private const val POP_ISOLATE = '\u2069'
