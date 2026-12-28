package app.katari.sync.server.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.lang.module.ModuleDescriptor.Version
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** A published release of the server, as admins are told about it. */
data class ServerRelease(val version: String, val page: String)

/** The server's releases on GitHub. */
internal class ServerReleases(private val runningVersion: String) {
    private val client = HttpClient.newBuilder()
        .connectTimeout(TIMEOUT)
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    /** See [newerServerRelease]. Throws when GitHub can't be read. */
    fun newer(): ServerRelease? {
        val running = Version.parse(runningVersion)
        val releases = mutableListOf<GitHubRelease>()
        var page = 1
        // GitHub lists the newest first, so everything newer than a release is on its page or one before it.
        do {
            val listed = releasesPage(page++)
            releases += listed
        } while (listed.isNotEmpty() && listed.none { release -> release.serverVersion?.let { it <= running } == true })
        return newerServerRelease(releases, runningVersion)
    }

    /** Empty past the end of the list. */
    private fun releasesPage(page: Int): List<GitHubRelease> {
        val request = HttpRequest.newBuilder(URI("$RELEASES&page=$page"))
            .timeout(TIMEOUT)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "katari-sync-server/$runningVersion")
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { "GitHub answered HTTP ${response.statusCode()}" }
        return json.decodeFromString(response.body())
    }

    private companion object {
        const val RELEASES = "https://api.github.com/repos/pa2x2/katari/releases?per_page=100"
        val TIMEOUT: Duration = Duration.ofSeconds(30)
    }
}

/** A release of the repository, where the apps and the server release side by side. */
@Serializable
internal class GitHubRelease(
    @SerialName("tag_name") val tag: String,
    val draft: Boolean,
    val prerelease: Boolean,
    @SerialName("html_url") val page: String,
) {
    /** Null for a release of something other than the server. */
    val serverVersion: Version?
        get() = if (tag.startsWith(TAG_PREFIX)) Version.parse(tag.removePrefix(TAG_PREFIX)) else null
}

/**
 * The newest of the server's [releases] after [runningVersion], or null when there is none. A stable server hears of
 * stable versions only, a nightly, such as 1.7.0-nightly.20100, of nightlies too. A version with a suffix counts as a
 * nightly whatever GitHub's pre-release flag says, since the flag can be forgotten or changed after publishing.
 *
 * [runningVersion] itself may be missing from [releases]: a nightly is deleted after a few days.
 */
internal fun newerServerRelease(releases: List<GitHubRelease>, runningVersion: String): ServerRelease? {
    val hearsOfNightlies = '-' in runningVersion
    return releases
        .filter { !it.draft && it.tag.startsWith(TAG_PREFIX) }
        .filter { hearsOfNightlies || !(it.prerelease || '-' in it.tag.removePrefix(TAG_PREFIX)) }
        .map { ServerRelease(version = it.tag.removePrefix(TAG_PREFIX), page = it.page) }
        .maxByOrNull { Version.parse(it.version) }
        ?.takeIf { Version.parse(it.version) > Version.parse(runningVersion) }
}

private const val TAG_PREFIX = "sync-server-v"
