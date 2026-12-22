package eu.kanade.tachiyomi.source.entry

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How long an entry's content is, in the unit its kind of content is measured in. */
@Serializable
sealed interface EntryLength {
    /** How long a video or a recording plays. */
    @Serializable
    @SerialName("duration")
    data class Duration(val value: kotlin.time.Duration) : EntryLength

    /** How many pages a comic, a gallery or a book has. */
    @Serializable
    @SerialName("pages")
    data class Pages(val count: Int) : EntryLength
}
