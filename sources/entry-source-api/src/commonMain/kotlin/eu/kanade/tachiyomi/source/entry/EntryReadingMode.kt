package eu.kanade.tachiyomi.source.entry

import kotlinx.serialization.Serializable

/** How the pages of a comic or book are meant to be read. */
@Serializable
enum class EntryReadingMode {
    /** Pages turn from right to left, as in most manga. */
    RIGHT_TO_LEFT,

    /** Pages turn from left to right, as in most western comics. */
    LEFT_TO_RIGHT,

    /** One continuous vertical strip, as in most webtoons. A book scrolls. */
    LONG_STRIP,
}
