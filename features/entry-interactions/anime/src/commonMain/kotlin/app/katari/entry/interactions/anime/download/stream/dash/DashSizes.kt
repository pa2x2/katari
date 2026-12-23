package app.katari.entry.interactions.anime.download.stream.dash

import app.katari.entry.interactions.anime.download.stream.StreamSizes
import app.katari.entry.interactions.anime.download.stream.fetchText
import app.katari.entry.interactions.anime.download.stream.requireRemoteManifest
import app.katari.video.engine.dash.DashManifest
import app.katari.video.engine.dash.DashRepresentation
import app.katari.video.engine.dash.readDashManifest
import eu.kanade.tachiyomi.source.entry.VideoRequest
import okhttp3.OkHttpClient
import tachiyomi.domain.entry.model.PreferredHeight

/** What the manifest [request] names says about the size of its representations. */
internal suspend fun OkHttpClient.dashSizes(
    request: VideoRequest,
    isDecodable: (DashRepresentation) -> Boolean,
): StreamSizes {
    requireRemoteManifest(request)
    val remote = fetchText(request)
    return DashSizes(readDashManifest(remote.text, remote.url), isDecodable)
}

private class DashSizes(
    private val manifest: DashManifest,
    private val isDecodable: (DashRepresentation) -> Boolean,
) : StreamSizes {
    override val heights: List<Int> = manifest.periods
        .flatMap { it.playableVideo(isDecodable) }
        .mapNotNull(DashRepresentation::height)
        .distinct()

    override fun bytes(quality: PreferredHeight): Long? =
        estimatedBytes(chooseDashRepresentations(manifest, quality, isDecodable).keys)
}
