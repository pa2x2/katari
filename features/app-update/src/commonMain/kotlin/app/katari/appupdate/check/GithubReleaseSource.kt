package app.katari.appupdate.check

import app.katari.appupdate.AppUpdateError
import app.katari.appupdate.AppUpdateException
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.CacheControl
import okhttp3.Headers
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

class GithubReleaseSource(
    private val network: NetworkHelper,
    private val json: Json,
) {

    /**
     * The repository's latest releases, newest first, read a page at a time until one has a release that is
     * [farEnough]. One page is enough for whoever updated lately.
     */
    suspend fun releases(repository: String, farEnough: (GithubRelease) -> Boolean): List<GithubRelease> = buildList {
        var page = 1
        do {
            val listed = releasesAt("https://api.github.com/repos/$repository/releases?per_page=30&page=${page++}")
            addAll(listed)
        } while (listed.isNotEmpty() && listed.none(farEnough))
    }

    /** A release list in the shape of GitHub's, such as a local copy for testing. */
    suspend fun releasesAt(url: String): List<GithubRelease> {
        val request = GET(
            url,
            Headers.headersOf("Accept", "application/vnd.github+json", "X-GitHub-Api-Version", "2022-11-28"),
            CacheControl.FORCE_NETWORK,
        )
        return call(request).use {
            if ((it.code == 403 || it.code == 429) && it.header("x-ratelimit-remaining") == "0") {
                throw AppUpdateException(AppUpdateError.GithubRateLimited)
            }
            if (!it.isSuccessful) throw AppUpdateException(AppUpdateError.GithubStatus(it.code))
            try {
                json.decodeFromString<List<GithubRelease>>(it.body.string())
            } catch (_: SerializationException) {
                throw AppUpdateException(AppUpdateError.GithubUnexpected)
            } catch (_: IllegalArgumentException) {
                throw AppUpdateException(AppUpdateError.GithubUnexpected)
            } catch (_: IOException) {
                throw AppUpdateException(AppUpdateError.GithubUnreachable)
            }
        }
    }

    /**
     * The text of a small file of a release, such as a manifest, from its download URL; null when it is over
     * [MAX_FILE_BYTES]. Whoever publishes a release picks its files' sizes, so a larger one is never read into memory.
     */
    suspend fun fileText(url: String): String? = call(GET(url, cache = CacheControl.FORCE_NETWORK)).use {
        if (!it.isSuccessful) throw AppUpdateException(AppUpdateError.GithubStatus(it.code))
        try {
            val source = it.body.source()
            if (source.request(MAX_FILE_BYTES + 1)) null else source.buffer.readUtf8()
        } catch (_: IOException) {
            throw AppUpdateException(AppUpdateError.GithubUnreachable)
        }
    }

    private suspend fun call(request: Request): Response = try {
        network.client.newCall(request).await()
    } catch (e: CancellationException) {
        throw e
    } catch (_: IOException) {
        throw AppUpdateException(AppUpdateError.GithubUnreachable)
    }

    private companion object {
        const val MAX_FILE_BYTES = 64L * 1024
    }
}
