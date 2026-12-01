package app.katari.sync.server.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant

/** A published release of the server, as admins are told about it. */
data class ServerRelease(val version: String, val page: String)

/**
 * The server's releases on GitHub. The apps and the server release from one repository, the server's tagged
 * sync-server-v<version>, so its releases are picked out of the repository's list as the website picks them
 * (website/src/download/published-releases.ts).
 */
internal class ServerReleases(private val runningVersion: String) {
    private val client = HttpClient.newBuilder()
        .connectTimeout(TIMEOUT)
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * The release the website offers when it was published after the running version's, or null when the running
     * version is that release or newer, or isn't a published release at all. Throws when GitHub can't be read.
     */
    fun newer(): ServerRelease? {
        val request = HttpRequest.newBuilder(URI(RELEASES))
            .timeout(TIMEOUT)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "katari-sync-server/$runningVersion")
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { "GitHub answered HTTP ${response.statusCode()}" }
        val releases = json.decodeFromString<List<GitHubRelease>>(response.body())
            .filter { !it.draft && it.tag.startsWith(TAG_PREFIX) }
            .sortedByDescending { Instant.parse(it.publishedAt) }
        // The newest stable release, or the newest pre-release while there is none, as the website offers it.
        val offered = releases.firstOrNull { !it.prerelease } ?: releases.firstOrNull() ?: return null
        val running = releases.firstOrNull { it.tag == TAG_PREFIX + runningVersion } ?: return null
        if (Instant.parse(offered.publishedAt) <= Instant.parse(running.publishedAt)) return null
        return ServerRelease(version = offered.tag.removePrefix(TAG_PREFIX), page = offered.page)
    }

    @Serializable
    private class GitHubRelease(
        @SerialName("tag_name") val tag: String,
        val draft: Boolean,
        val prerelease: Boolean,
        @SerialName("published_at") val publishedAt: String,
        @SerialName("html_url") val page: String,
    )

    private companion object {
        // Covers years of releases of the apps and the server, so the server's newest is among them.
        const val RELEASES = "https://api.github.com/repos/pa2x2/katari/releases?per_page=100"
        const val TAG_PREFIX = "sync-server-v"
        val TIMEOUT: Duration = Duration.ofSeconds(30)
    }
}
