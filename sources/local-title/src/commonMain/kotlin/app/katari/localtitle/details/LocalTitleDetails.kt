package app.katari.localtitle.details

import app.katari.core.common.chapter.ChapterNumberText
import app.katari.core.common.entry.EntryStatus
import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

/**
 * What a title's `details.json` says about it, or the title's files say inside. What it leaves out is left as it was
 * found.
 */
@Serializable
data class LocalTitleDetails(
    val title: String? = null,
    val alternativeTitles: List<String>? = null,
    val author: String? = null,
    val artist: String? = null,
    val description: String? = null,
    val genre: List<String>? = null,
    @Serializable(with = StatusSerializer::class)
    val status: EntryStatus? = null,
    val language: String? = null,
    @Serializable(with = ReadingModeSerializer::class)
    val readingMode: EntryReadingMode? = null,
    /** Path in the title's folder, with `/` between folders. */
    val cover: String? = null,
    /** Path of a wide picture, as the cover's. */
    val background: String? = null,
    /** Whether the title is one chapter for good, as a film is. */
    val singleChapter: Boolean? = null,
    /** The chapters of the title in reading order; null leaves the chapters to the files' names. */
    val chapters: List<Chapter>? = null,
    /**
     * Paths of files that are no chapters or tracks though their names say so. Without this, [chapters] and the tracks
     * of a chapter are all there are; with it, even empty, other files are shown as well where their names put them.
     */
    val leftOut: List<String>? = null,
) {
    /**
     * Those of the files at [found], named as chapters or as a chapter's tracks, that are shown beside the [listed]
     * ones; that is null where this lists none.
     */
    fun shownBeside(listed: Collection<String>?, found: Sequence<String>): Sequence<String> {
        if (listed != null && leftOut == null) return emptySequence()
        val others = listed.orEmpty().toSet() + leftOut.orEmpty()
        return found.filter { it !in others }
    }

    /** The first chapter whose number isn't one, which the apps would show without any; null where all are. */
    fun chapterWithWrongNumber(): Chapter? =
        chapters?.find { it.number != null && ChapterNumberText.normalize(it.number.content) == null }

    // A type's name is shown to the person when one misses its file
    @Serializable
    @SerialName("chapter")
    data class Chapter(
        /** Path in the title's folder, with `/` between folders. */
        val file: String,
        val name: String? = null,
        /** A JSON string or number; null for a chapter without one. */
        val number: JsonPrimitive? = null,
        val group: String? = null,
        val date: LocalDate? = null,
        val summary: String? = null,
        /** Path of a still picture, as [file]. */
        val preview: String? = null,
        /** Whether it is outside the main story. */
        val filler: Boolean? = null,
        /** The tracks of an episode; null leaves them to the files named after its video. */
        val subtitles: List<Track>? = null,
        val audio: List<Track>? = null,
    )

    @Serializable
    @SerialName("track")
    data class Track(
        /** Path in the title's folder, as a chapter's. */
        val file: String,
        /** A BCP 47 tag, such as `en`. */
        val language: String? = null,
        val name: String? = null,
    )
}
