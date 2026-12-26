package eu.kanade.tachiyomi.ui.browse.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import tachiyomi.domain.entry.model.Entry

/** The titles of a catalogue picked to join the library together, by entry ID. One that is in it can't be picked. */
class CatalogSelection {
    private val mutableIds = MutableStateFlow<Set<Long>>(emptySet())
    val ids: StateFlow<Set<Long>> = mutableIds.asStateFlow()

    fun toggle(entry: Entry) {
        if (entry.favorite) return
        mutableIds.update { if (entry.id in it) it - entry.id else it + entry.id }
    }

    fun select(entries: List<Entry>) = mutableIds.update { ids ->
        ids + entries.filterNot(Entry::favorite).map(Entry::id)
    }

    fun clear() {
        mutableIds.value = emptySet()
    }
}

/** What is picked in [selection]; empty in a catalogue whose titles can't be. */
@Composable
internal fun rememberSelectedIds(selection: CatalogSelection?): State<Set<Long>> =
    remember(selection) { selection?.ids ?: MutableStateFlow(emptySet()) }.collectAsState()
