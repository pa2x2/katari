package app.katari.entry.viewer.settings

import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import kotlinx.coroutines.flow.Flow

/** What a series' source suggests for viewing it, which settings with a [ViewerSettingDefinition.suggest] follow. */
data class SourceSuggestions(val readingMode: EntryReadingMode? = null)

/** The [SourceSuggestions] for the series that the title [seriesId] stands for; it follows changes. */
fun interface ViewerSourceSuggestions {
    fun observe(seriesId: Long): Flow<SourceSuggestions>
}
