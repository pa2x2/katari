package eu.kanade.tachiyomi.ui.download.notification

import app.katari.core.platform.PlatformContext
import tachiyomi.i18n.MR
import tachiyomi.i18n.and_more
import tachiyomi.i18n.list_pair
import tachiyomi.i18n.name_value
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource

/** What failed and why, as a line of a notification that tells of several. */
internal data class FailureLine(val title: String, val child: String?, val reason: String)

/** The first of the failures that may be [named], and how many of all [count] they leave out; null for none. */
internal fun PlatformContext.failureLines(named: List<FailureLine>, count: Int): String? {
    if (named.isEmpty()) return null
    val lines = named.take(MAX_LINES).map { (title, child, reason) ->
        val what = child?.let { stringResource(MR.strings.list_pair, title, it) } ?: title
        stringResource(MR.strings.name_value, what, reason)
    }
    val left = count - lines.size
    val rest = if (left > 0) pluralStringResource(MR.plurals.and_more, left, left) else null
    return (lines + listOfNotNull(rest)).joinToString("\n")
}

private const val MAX_LINES = 4
