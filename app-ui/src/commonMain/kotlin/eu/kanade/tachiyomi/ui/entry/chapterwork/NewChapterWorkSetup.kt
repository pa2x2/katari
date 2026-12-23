package eu.kanade.tachiyomi.ui.entry.chapterwork

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.domain.entry.model.Entry

/** What one kind of chapter work needs before it can work on the new chapters of entries that are set to get it. */
interface NewChapterWorkSetup {
    /** Whether something is missing for the entries last given to [watch]. */
    val missing: StateFlow<Boolean>

    fun watch(entries: List<Entry>)

    /** Lists what is missing for [entries], if anything is. */
    fun open(entries: List<Entry>)

    /** Says under the choice that something is [missing], and leads to it. */
    @Composable
    fun MissingRow(onSetUp: () -> Unit)

    @Composable
    fun Overlay()
}
