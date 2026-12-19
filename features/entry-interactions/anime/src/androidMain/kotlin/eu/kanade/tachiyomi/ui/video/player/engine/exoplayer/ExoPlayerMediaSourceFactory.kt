package eu.kanade.tachiyomi.ui.video.player.engine.exoplayer

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import app.katari.video.engine.spi.loading.VideoRequestHeaders
import app.katari.video.engine.spi.loading.resolvedRequest
import app.katari.video.engine.spi.loading.siblingDocumentUri
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.entry.VideoStream
import okhttp3.OkHttpClient

/**
 * Where the ExoPlayer engine loads a stream from: OkHttp with the stream's headers and user agent, then
 * [rewriteDownloadedSiblingUri] for downloaded playlists and manifests and the per-track headers, then the media
 * cache for http(s) streams.
 */
@OptIn(markerClass = [UnstableApi::class])
internal fun buildExoPlayerMediaSourceFactory(
    context: Context,
    networkHelper: NetworkHelper,
    client: OkHttpClient,
    mediaCache: ExoPlayerMediaCache,
    stream: VideoStream,
): DefaultMediaSourceFactory {
    val headers = VideoRequestHeaders(stream, networkHelper::defaultUserAgentProvider)
    val streamUri = Uri.parse(stream.resolvedRequest.url)

    val okHttpDataSourceFactory = OkHttpDataSource.Factory(client)
        .setUserAgent(headers.userAgent)
        .setDefaultRequestProperties(headers.stream)
    val defaultDataSourceFactory = DefaultDataSource.Factory(context, okHttpDataSourceFactory)
    val resolvedDataSourceFactory = ResolvingDataSource.Factory(defaultDataSourceFactory) { dataSpec ->
        val resolvedUri = rewriteDownloadedSiblingUri(baseUri = streamUri, candidateUri = dataSpec.uri)
        val resolvedDataSpec = if (resolvedUri == dataSpec.uri) {
            dataSpec
        } else {
            dataSpec.buildUpon().setUri(resolvedUri).build()
        }
        val trackHeaders = headers.trackExtras(resolvedUri.toString())
        if (trackHeaders.isEmpty()) {
            resolvedDataSpec
        } else {
            resolvedDataSpec.withAdditionalHeaders(trackHeaders)
        }
    }
    val dataSourceFactory: DataSource.Factory = if (streamUri.scheme.equals("http", ignoreCase = true) ||
        streamUri.scheme.equals("https", ignoreCase = true)
    ) {
        CacheDataSource.Factory()
            .setCache(mediaCache.cache)
            .setUpstreamDataSourceFactory(resolvedDataSourceFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    } else {
        resolvedDataSourceFactory
    }

    return DefaultMediaSourceFactory(dataSourceFactory)
}

/**
 * ExoPlayer resolves a relative reference in a downloaded HLS playlist or DASH manifest against its document URI,
 * which yields a document ID of just the file name; the file is the playlist's or manifest's sibling in the download's
 * tree.
 */
private fun rewriteDownloadedSiblingUri(baseUri: Uri, candidateUri: Uri): Uri {
    if (baseUri.scheme != "content" || candidateUri.scheme != "content") return candidateUri
    val baseDocumentId = runCatching { DocumentsContract.getDocumentId(baseUri) }.getOrNull() ?: return candidateUri
    val candidateDocumentId =
        runCatching { DocumentsContract.getDocumentId(candidateUri) }.getOrNull() ?: return candidateUri
    val baseParentDocumentId = baseDocumentId.substringBeforeLast('/', missingDelimiterValue = "")
    if (candidateDocumentId.startsWith("$baseParentDocumentId/")) return candidateUri
    return siblingDocumentUri(baseUri, candidateDocumentId) ?: candidateUri
}
