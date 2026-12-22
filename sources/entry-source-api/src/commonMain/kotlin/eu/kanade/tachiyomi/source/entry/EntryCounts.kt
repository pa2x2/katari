package eu.kanade.tachiyomi.source.entry

import dev.drewhamilton.poko.Poko
import kotlinx.serialization.Serializable

/**
 * How many people read, like and follow an entry at its source. A count the source doesn't give is null, unlike 0.
 *
 * @property views how many times the entry was opened.
 * @property likes how many people like it.
 * @property followers how many people follow it or have it in their library.
 */
@Serializable
@Poko
class EntryCounts(
    val views: Long? = null,
    val likes: Long? = null,
    val followers: Long? = null,
)
