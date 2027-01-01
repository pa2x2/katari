package eu.kanade.tachiyomi.ui.entry.chapters.selected

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.entry.interactions.child.EntryChildProgressLabel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** The one chapter selected in a list, with what the app knows of it. */
@Immutable
data class SelectedChapter(
    /** The title listing the chapter, which for a merged one isn't its [owner]. */
    val entry: Entry,
    val owner: Entry,
    val chapter: EntryChapter,
    /** When the chapter was looked at, which its lock at its source is told by. */
    val lockTime: Long,
    /** Whether the title has chapters in more than one language. */
    val showLanguage: Boolean,
    /** Where the person left the chapter; null for one they haven't started. */
    val progress: EntryChildProgressLabel?,
    /** How long a chapter not started yet is expected to take; null where nothing tells. */
    val estimatedMillis: Long?,
    val spentMillis: Long?,
    /** When it was last read or watched, in epoch milliseconds. */
    val lastConsumedAt: Long?,
    /** Null while it is being measured too. */
    val downloadBytes: Long? = null,
)

/** What the app knows of chapter [chapterId] as the title [entryId] lists it; null without one, and until it's known. */
@Composable
fun rememberSelectedChapter(chapterId: Long?, entryId: Long?): SelectedChapter? {
    val viewModel = metroViewModel<SelectedChapterViewModel>()
    LaunchedEffect(viewModel, chapterId, entryId) {
        viewModel.select(
            if (chapterId != null && entryId != null) SelectedChapterViewModel.Subject(chapterId, entryId) else null,
        )
    }
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    return selected?.takeIf { it.chapter.id == chapterId }
}
