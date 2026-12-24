package tachiyomi.domain.source.model

import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.sourceVisualName

data class Source(
    val id: Long,
    val lang: String,
    val name: String,
    val catalogue: EntryCatalogueDescription?,
    val supportedEntryTypes: Set<EntryType>? = null,
    val isStub: Boolean,
    val pin: Pins = Pins.unpinned,
    val isUsedLast: Boolean = false,
) {

    val visualName: String
        get() = sourceVisualName(name, lang)

    val key: () -> String = {
        when {
            isUsedLast -> "$id-lastused"
            else -> "$id"
        }
    }
}
