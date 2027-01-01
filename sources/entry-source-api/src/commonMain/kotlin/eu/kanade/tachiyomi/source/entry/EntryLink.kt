package eu.kanade.tachiyomi.source.entry

import dev.drewhamilton.poko.Poko
import kotlinx.serialization.Serializable

/**
 * A page about an entry elsewhere on the web, such as its publisher's or its author's.
 *
 * @property label what the link is called, such as "Official site".
 * @property url the page's address, starting with `http://` or `https://`.
 * @property language the language the page is in, as a BCP 47 tag; null when the source doesn't say.
 */
@Serializable
@Poko
class EntryLink(
    val label: String,
    val url: String,
    val language: String? = null,
)
