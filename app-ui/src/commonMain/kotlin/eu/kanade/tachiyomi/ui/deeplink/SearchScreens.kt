package eu.kanade.tachiyomi.ui.deeplink

import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen

private val WEB_ADDRESS = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

/** Whether [text] is the address of a web page and nothing else. */
fun isWebAddress(text: String): Boolean = WEB_ADDRESS.matches(text.trim())

/**
 * The screen for a search the person typed or another app sent: what a pasted web address opens, or what the sources
 * find for anything else. [extensionFilter] is the package of the only extension to ask.
 */
fun searchScreen(query: String, extensionFilter: String? = null): Screen =
    if (isWebAddress(query)) {
        DeepLinkScreen(query.trim(), extensionFilter)
    } else {
        GlobalSearchScreen(query, extensionFilter)
    }
