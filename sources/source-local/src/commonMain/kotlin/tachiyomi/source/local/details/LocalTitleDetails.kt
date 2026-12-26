package tachiyomi.source.local.details

import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import tachiyomi.source.local.LocalEntryMetadata

/** What a title's `details.json` says about it. What it leaves out is left as it was found. */
@Serializable
internal class LocalTitleDetails(
    val title: String? = null,
    val author: String? = null,
    val artist: String? = null,
    val description: String? = null,
    val genre: List<String>? = null,
    val status: Int? = null,
    val language: String? = null,
    /** Every chapter of the title in reading order; null leaves the chapters to the files' names. */
    val chapters: List<Chapter>? = null,
) {
    // A type's name is shown to the person when one misses its file
    @Serializable
    @SerialName("chapter")
    class Chapter(
        /** Path in the title's folder, with `/` between folders. */
        val file: String,
        val name: String? = null,
        /** A JSON string or number; null for a chapter without one. */
        val number: JsonPrimitive? = null,
        val group: String? = null,
        val date: LocalDate? = null,
        /** The tracks of an episode; null leaves them to the files named after its video. */
        val subtitles: List<Track>? = null,
        val audio: List<Track>? = null,
    )

    @Serializable
    @SerialName("track")
    class Track(
        /** Path in the title's folder, as a chapter's. */
        val file: String,
        /** A BCP 47 tag, such as `en`. */
        val language: String? = null,
        val name: String? = null,
    )

    fun applyTo(entry: LocalEntryMetadata) {
        title?.let { entry.title = it }
        author?.let { entry.author = it }
        artist?.let { entry.artist = it }
        description?.let { entry.description = it }
        genre?.let { entry.genre = it }
        status?.let { entry.status = it }
        language?.let { entry.language = it }
    }
}
