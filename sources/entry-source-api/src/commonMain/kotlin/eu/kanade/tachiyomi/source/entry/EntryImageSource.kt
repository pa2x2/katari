package eu.kanade.tachiyomi.source.entry

import app.katari.core.common.network.awaitSuccessForCaller
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.ProgressListener
import eu.kanade.tachiyomi.network.newCachelessCallWithProgress
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Optional capability for sources that can load manga-like image pages.
 */
interface EntryImageSource : ArtworkSource {

    /** Default network client for image pages, covers and stills. */
    override val client: OkHttpClient

    /** Default headers for image pages, covers and stills. */
    override val headers: Headers

    /**
     * Resolves the final image URL for [page].
     */
    suspend fun getImageUrl(page: EntryImagePage): String = page.imageUrl ?: page.url

    /**
     * Builds the request used to download the resolved image URL.
     */
    fun imageRequest(page: EntryImagePage, imageUrl: String): Request

    /**
     * Downloads the image for [page].
     */
    suspend fun getImage(page: EntryImagePage, progress: ProgressListener? = null): Response {
        val imageUrl = page.imageUrl ?: getImageUrl(page)
        val request = imageRequest(page, imageUrl)
        val listener = progress ?: object : ProgressListener {
            override fun update(bytesRead: Long, contentLength: Long, done: Boolean) = Unit
        }
        return client.newCachelessCallWithProgress(request, listener).awaitSuccessForCaller()
    }

    /**
     * Builds the request for the music of [page]'s [EntryImagePage.musicKey], right before it plays or downloads.
     * Defaults to a GET of the key as a URL with [headers]; override when the key isn't a URL, or when the music needs
     * another request first, like a short-lived signed link.
     */
    suspend fun musicRequest(page: EntryImagePage): Request = GET(requireNotNull(page.musicKey), headers)

    /** Downloads the music of [page]'s [EntryImagePage.musicKey]. */
    suspend fun getMusic(page: EntryImagePage): Response =
        client.newCall(musicRequest(page)).awaitSuccessForCaller()
}

/**
 * Optional capability for image sources that can resume a partial download.
 */
interface ResumableEntryImageSource : EntryImageSource {

    /**
     * Downloads the image for [page], requesting bytes after [existingSize] when possible.
     */
    suspend fun getImage(
        page: EntryImagePage,
        progress: ProgressListener?,
        existingSize: Long,
    ): Response {
        val imageUrl = page.imageUrl ?: getImageUrl(page)
        val request = imageRequest(page, imageUrl)
        val listener = progress ?: object : ProgressListener {
            override fun update(bytesRead: Long, contentLength: Long, done: Boolean) = Unit
        }
        return client.newCachelessCallWithProgress(request, listener, existingSize).awaitSuccessForCaller()
    }
}
