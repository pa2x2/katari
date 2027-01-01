package tachiyomi.i18n.text

import tachiyomi.i18n.locale.isRightToLeftLetter
import tachiyomi.i18n.locale.textsRunRightToLeft

/** A text as the app shows it, from how the string files hold it. */
internal fun String.asAppText(): String = unescapeQuotes().inTextDirection()

// TODO: janky workaround for https://github.com/icerockdev/moko-resources/issues/337
private fun String.unescapeQuotes() = replace("""\""", """"""")

/**
 * A right-to-left text that starts with a name in Latin letters, such as "Katari", marked as running right to left all
 * the same: text takes its direction from its first letter.
 */
private fun String.inTextDirection(): String {
    if (!textsRunRightToLeft()) return this
    val startsRightToLeft = firstOrNull(Char::isLetter)?.isRightToLeftLetter() ?: return this
    return if (!startsRightToLeft && any(Char::isRightToLeftLetter)) "$RIGHT_TO_LEFT_MARK$this" else this
}
