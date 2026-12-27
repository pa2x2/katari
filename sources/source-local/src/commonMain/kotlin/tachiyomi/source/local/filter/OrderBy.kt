package tachiyomi.source.local.filter

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryFilter
import tachiyomi.i18n.*

internal class OrderBy private constructor(localize: (StringResource) -> String, selection: Selection) :
    EntryFilter.Sort(
        localize(MR.strings.local_filter_order_by),
        arrayOf(localize(MR.strings.title), localize(MR.strings.date)),
        selection,
    ) {
    val byDate: Boolean
        get() = state?.index == DATE

    val ascending: Boolean
        get() = state?.ascending ?: true

    companion object {
        private const val TITLE = 0
        private const val DATE = 1

        fun title(localize: (StringResource) -> String) = OrderBy(localize, Selection(TITLE, ascending = true))

        fun newest(localize: (StringResource) -> String) = OrderBy(localize, Selection(DATE, ascending = false))
    }
}
