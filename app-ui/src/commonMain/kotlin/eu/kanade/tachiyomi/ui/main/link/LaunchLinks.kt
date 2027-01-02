package eu.kanade.tachiyomi.ui.main.link

import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import eu.kanade.tachiyomi.ui.main.destination.HomeDestinations
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.net.URI
import java.net.URISyntaxException

/**
 * The links a platform whose system starts the app with plain links takes from a launch, as the Android manifest's
 * intent filters choose the links that reach the main activity: those of the schemes the system opens with the app, and
 * backup files. What each opens is [AppLink]'s to say, as on Android, except a search, `katari://search?q=…`, which
 * stands in for the search intents Android's system search and assistant send: a terminal, a browser keyword or a
 * launcher's shortcut starts one with it. Anything running on the device can hand the app links, so a link only opens a
 * screen: nothing is added or restored before the user confirms it there.
 */
object LaunchLinks {
    private const val FILE_SCHEME = "file"
    private const val SEARCH_SCHEME = "katari"
    private const val SEARCH_HOST = "search"
    private const val SEARCH_QUERY = "q"
    private val linkSchemes = setOf("katari", "tachiyomi", "app.katari", "katari-sync")

    /** What [link], an absolute URI, opens, or null when a launch doesn't open it. */
    fun destinationOf(link: String): HomeDestination? {
        val uri = try {
            URI(link)
        } catch (_: URISyntaxException) {
            return null
        }
        val parts = UriLinkParts(uri)
        if (parts.scheme == SEARCH_SCHEME && parts.host == SEARCH_HOST) {
            return parts.queryParameter(SEARCH_QUERY)?.takeIf(String::isNotBlank)?.let(HomeDestination::Search)
        }
        val appLink = AppLink.of(parts) ?: return null
        return when (uri.scheme) {
            FILE_SCHEME -> appLink.takeIf { it is AppLink.RestoreBackup }
            in linkSchemes -> appLink
            else -> null
        }?.let(HomeDestination::Link)
    }

    fun isFile(uri: URI): Boolean = uri.scheme == FILE_SCHEME

    /**
     * Opens the last of [links] in [destinations], the one that would stay on screen. Those this version doesn't open
     * are logged.
     */
    fun open(links: List<String>, destinations: HomeDestinations) {
        links.mapNotNull { link ->
            destinationOf(link).also {
                if (it == null) logcat(LogPriority.WARN) { "Not opening $link: not a link or file Katari opens" }
            }
        }.lastOrNull()?.let(destinations::open)
    }
}
