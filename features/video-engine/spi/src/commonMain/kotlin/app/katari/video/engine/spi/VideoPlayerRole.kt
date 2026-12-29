package app.katari.video.engine.spi

import okhttp3.Interceptor
import okhttp3.OkHttpClient

/** What a player is for, which decides how a [VideoEngine] sets it up. */
sealed interface VideoPlayerRole {
    /**
     * The player the viewer watches. It holds audio focus, pauses when the audio output goes away, keeps the device
     * awake while it plays, and seeks back and forward by [seekStepMs]. Each request it sends for its stream and
     * tracks passes through [requests].
     */
    class Watched(val seekStepMs: Long, val requests: Interceptor) : VideoPlayerRole

    /** The silent player behind the seek preview: small video frames only, and it never starts playing by itself. */
    data object SeekPreview : VideoPlayerRole

    /** A player in the immersive feed, which plays without taking audio focus. */
    data object Feed : VideoPlayerRole

    /**
     * A track of music the comic reader plays under a chapter's pages: sound only, and without taking audio focus,
     * which the reader holds for all its tracks at once so one fading into the next doesn't pause the other.
     */
    data object Music : VideoPlayerRole
}

/** [client] as a player in this role sends its stream's requests through. */
fun VideoPlayerRole.client(client: OkHttpClient): OkHttpClient = when (this) {
    // First, as an interceptor of the client may answer a request itself
    is VideoPlayerRole.Watched -> client.newBuilder().apply { interceptors().add(0, requests) }.build()
    VideoPlayerRole.SeekPreview, VideoPlayerRole.Feed, VideoPlayerRole.Music -> client
}
