package eu.kanade.tachiyomi.source.entry

import kotlinx.serialization.Serializable

/** The age a title is meant for, from the lowest to the highest. */
@Serializable
enum class EntryContentRating {
    /** Suitable for all ages. */
    EVERYONE,

    /** Suitable for teens: may have violence, suggestive themes or strong language. */
    TEEN,

    /** Suitable for mature readers: may have intense violence, gore, sexual content or strong language. */
    MATURE,

    /** For adults only. */
    ADULTS,
}
