package tachiyomi.source.local.filter

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryFilter
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.i18n.*

/** Which types of titles to list: all of them, or the one picked. */
internal class TypeFilter(
    localize: (StringResource) -> String,
    typeName: (EntryType) -> StringResource,
) : EntryFilter.Select<String>(
    localize(MR.strings.action_display_entry_type_badge),
    (listOf(MR.strings.all) + EntryType.entries.map(typeName)).map(localize).toTypedArray(),
) {
    /** Null for all of them. */
    val type: EntryType?
        get() = EntryType.entries.getOrNull(state - 1)
}
