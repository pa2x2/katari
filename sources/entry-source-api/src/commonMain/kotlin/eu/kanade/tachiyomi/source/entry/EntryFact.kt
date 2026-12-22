package eu.kanade.tachiyomi.source.entry

import dev.drewhamilton.poko.Poko
import kotlinx.serialization.Serializable

/**
 * Something else a source says about an entry, such as its publisher or the year it began, shown as it is.
 *
 * @property label what the fact is, such as "Publisher", in the source's language.
 * @property value the fact itself, such as "Kodansha".
 */
@Serializable
@Poko
class EntryFact(
    val label: String,
    val value: String,
)
