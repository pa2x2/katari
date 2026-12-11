package app.katari.subtitlesearch.api.download

import kotlin.time.Instant

sealed interface SubtitleDownloadResult {
    /** [content] is the subtitle file as the service gave it; [fileName] says its format, such as "Frieren.20.srt". */
    data class Downloaded(val content: ByteArray, val fileName: String) : SubtitleDownloadResult {
        override fun equals(other: Any?) =
            other is Downloaded && fileName == other.fileName && content.contentEquals(other.content)

        override fun hashCode() = 31 * fileName.hashCode() + content.contentHashCode()
    }

    /** No downloads are left today; [resetsAt] is null when the service didn't say when more come. */
    data class LimitReached(val resetsAt: Instant?) : SubtitleDownloadResult

    /** [reached] is false when the service couldn't be connected to, true when it answered with an error. */
    data class Failed(val reached: Boolean) : SubtitleDownloadResult
}
