package eu.kanade.tachiyomi.source.entry

import dev.drewhamilton.poko.Poko
import kotlinx.serialization.Serializable

/**
 * How many people read and like a chapter at its source. A count the source doesn't give is null, unlike 0.
 *
 * @property views how many times the chapter was opened.
 * @property likes how many people like it.
 */
@Serializable
@Poko
class ChapterCounts(
    val views: Long? = null,
    val likes: Long? = null,
)
