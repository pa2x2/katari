package app.katari.entry.interactions.manga.download.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Which track each page of a chapter on the device plays under, stored as [FILE_NAME] beside the page images, in the
 * chapter's folder or its CBZ, with the tracks as files of their own there. Downloads write it; downloaded and local
 * chapters that have one play their music offline.
 *
 * Pages are named as their image files are without the extension ("007" for `007.jpg`), and a tall page split into
 * several images (`007__001.jpg`, `007__002.jpg`) by the name it was split from, so each of its parts plays its track.
 */
@Serializable
internal class ChapterMusicManifest(
    /** The track's file name in the chapter, by page name. */
    val tracks: Map<String, String>,
) {
    fun trackOf(pageFileName: String?): String? = pageFileName?.let { tracks[pageName(it)] }

    companion object {
        const val FILE_NAME = "music.json"

        private val json = Json { ignoreUnknownKeys = true }

        /** A track's file extension by the subtype of its audio MIME type, for a file manager to tell it is sound. */
        private val trackExtensions = mapOf(
            "mpeg" to "mp3",
            "mp3" to "mp3",
            "mp4" to "m4a",
            "x-m4a" to "m4a",
            "aac" to "aac",
            "ogg" to "ogg",
            "opus" to "ogg",
            "wav" to "wav",
            "x-wav" to "wav",
            "flac" to "flac",
        )
        private const val UNKNOWN_TRACK_EXTENSION = "audio"
        private val trackFileName = Regex(
            "^music-\\d+\\.(?:${(trackExtensions.values + UNKNOWN_TRACK_EXTENSION).distinct().joinToString("|")})$",
        )

        /** The file name of a chapter's [number]th track without its extension. */
        fun trackStem(number: Int): String = "music-$number"

        /** The file name of a chapter's [number]th track, its MIME type's subtype [mimeSubtype] giving its extension. */
        fun trackFileName(number: Int, mimeSubtype: String?): String =
            "${trackStem(number)}.${trackExtensions[mimeSubtype] ?: UNKNOWN_TRACK_EXTENSION}"

        fun pageName(fileName: String): String = fileName.substringBeforeLast('.').substringBefore("__")

        /**
         * Whether [fileName] is the manifest or a track rather than a page, which spares reading a file that can't be
         * an image to find out.
         */
        fun isChapterMusicFile(fileName: String?): Boolean =
            fileName != null && (fileName == FILE_NAME || trackFileName.matches(fileName))

        fun encode(manifest: ChapterMusicManifest): String = json.encodeToString(manifest)

        /** The manifest [text] holds, or null when it isn't one, which leaves the chapter without music. */
        fun decode(text: String): ChapterMusicManifest? = try {
            json.decodeFromString<ChapterMusicManifest>(text)
        } catch (_: IllegalArgumentException) {
            // Malformed JSON, a SerializationException
            null
        }
    }
}
