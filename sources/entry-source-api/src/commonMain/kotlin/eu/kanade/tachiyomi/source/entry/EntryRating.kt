package eu.kanade.tachiyomi.source.entry

import dev.drewhamilton.poko.Poko
import kotlinx.serialization.Serializable

/**
 * What a source's users think of an entry.
 *
 * @property score from 0 to 100, whatever scale the service uses itself; the host shows it out of 10.
 * @property votes how many people rated it, null when the source doesn't say.
 */
@Serializable
@Poko
class EntryRating(
    val score: Int,
    val votes: Int? = null,
)
