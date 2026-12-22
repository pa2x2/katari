package eu.kanade.presentation.entry.chapterwork

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import app.katari.presentation.kit.list.ChapterWorkMark
import app.katari.presentation.kit.list.ChapterWorkMarkState
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.statusText

/** How the entry screen shows and changes its chapters' background work, one [ChapterWorkKindUi] per kind it offers. */
@Immutable
class EntryChapterWorkUi(val kinds: List<ChapterWorkKindUi>) {
    /** The work on [chapter] alone, for its row or its title's page. */
    fun rowWork(chapter: EntryChapterList.Item): List<ChapterRowWork> = kinds.map { kind ->
        ChapterRowWork(kind.presentation, kind.statuses[chapter.id]) { action ->
            kind.onAction(listOf(chapter), action)
        }
    }
}

/** One kind of work on the entry screen's chapters: their statuses and what their menus ask of it. */
@Immutable
class ChapterWorkKindUi(
    val presentation: ChapterWorkPresentation,
    val statuses: Map<Long, EntryChapterWorkStatus>,
    val onAction: (List<EntryChapterList.Item>, ChapterWorkAction) -> Unit,
)

/** One kind of work on one chapter as its row shows it: a mark while it has a [status], and its menu's actions. */
@Immutable
class ChapterRowWork(
    val presentation: ChapterWorkPresentation,
    val status: EntryChapterWorkStatus?,
    val onAction: (ChapterWorkAction) -> Unit,
)

/** The marks of the [work] done or under way on a chapter, each naming its state for screen readers. */
@Composable
fun chapterWorkMarks(work: List<ChapterRowWork>): List<ChapterWorkMark> = work.mapNotNull { kind ->
    val status = kind.status ?: return@mapNotNull null
    ChapterWorkMark(
        icon = kind.presentation.icon,
        state = when (status) {
            EntryChapterWorkStatus.WaitingForDownload, EntryChapterWorkStatus.Queued -> ChapterWorkMarkState.Waiting
            is EntryChapterWorkStatus.Working -> ChapterWorkMarkState.Working
            EntryChapterWorkStatus.Done -> ChapterWorkMarkState.Done
            is EntryChapterWorkStatus.Failed -> ChapterWorkMarkState.Failed
        },
        description = kind.presentation.statusText(status),
    )
}
