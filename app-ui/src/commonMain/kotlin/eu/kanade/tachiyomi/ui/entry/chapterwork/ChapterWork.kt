package eu.kanade.tachiyomi.ui.entry.chapterwork

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import eu.kanade.presentation.entry.chapterwork.ChapterWorkAction
import eu.kanade.presentation.entry.chapterwork.ChapterWorkItem
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.Entry

/** Every kind of chapter work one screen offers: their chapters' statuses and the actions their menus ask for. */
class ChapterWork(
    private val host: ChapterWorkHost,
    presentations: Set<ChapterWorkPresentation>,
) {
    val kinds: List<Kind> = presentations.sortedBy { it.order }.map { Kind(it, it.queueing(host)) }

    fun applicable(type: EntryType, sourceId: Long): List<Kind> =
        kinds.filter { it.presentation.feature.isApplicable(type, sourceId) }

    /** Statuses of the chapters of [entries] that are done, queued or failed, by kind. */
    fun statuses(entries: List<Entry>): Flow<ChapterWorkStatuses> = statusesOf { kind ->
        val flows = entries.filter { kind.feature.isApplicable(it.type, it.source) }.map(kind.feature::observeStatuses)
        if (flows.isEmpty()) {
            flowOf(emptyMap())
        } else {
            combine(flows) { maps -> maps.fold(emptyMap()) { all, map -> all + map } }
        }
    }

    /** Statuses of every chapter in the queue, of any entry, by kind. */
    fun queueStatuses(): Flow<ChapterWorkStatuses> = statusesOf { kind ->
        kind.feature.queue.map { queue -> queue.associate { it.chapterId to it.status } }
    }

    @Composable
    fun Overlays() {
        kinds.forEach { it.queueing.Overlay() }
        host.deletion.Overlay()
    }

    private fun statusesOf(
        of: (ChapterWorkPresentation) -> Flow<Map<Long, EntryChapterWorkStatus>>,
    ): Flow<ChapterWorkStatuses> {
        if (kinds.isEmpty()) return flowOf(ChapterWorkStatuses(emptyMap()))
        return combine(kinds.map { kind -> of(kind.presentation).map { kind.presentation.feature.kind to it } }) {
            ChapterWorkStatuses(it.toMap())
        }
    }

    inner class Kind internal constructor(
        val presentation: ChapterWorkPresentation,
        val queueing: ChapterWorkQueueing,
    ) {
        private val feature get() = presentation.feature

        /** Runs [action] on [items]; [statuses] are the statuses they are shown with. */
        fun run(items: List<ChapterWorkItem>, action: ChapterWorkAction, statuses: Map<Long, EntryChapterWorkStatus>) {
            val ids = items.map { it.id }
            when (action) {
                // Chapters already done or on their way are left alone; failed ones are queued afresh.
                ChapterWorkAction.START -> queueing.queue(
                    items.filter { statuses[it.id].let { it == null || it is EntryChapterWorkStatus.Failed } },
                )
                ChapterWorkAction.START_AGAIN, ChapterWorkAction.DOWNLOAD_AND_START -> queueing.queue(items)
                ChapterWorkAction.START_NOW -> host.scope.launch { feature.startNow(ids) }
                ChapterWorkAction.CANCEL -> host.scope.launch { feature.cancel(ids) }
                ChapterWorkAction.RETRY ->
                    items
                        .groupBy { (statuses[it.id] as? EntryChapterWorkStatus.Failed)?.failure?.help }
                        .forEach { (help, group) ->
                            when (help) {
                                ChapterWorkFailureHelp.QueueAfresh -> queueing.queue(group)
                                is ChapterWorkFailureHelp.SetUpEngine -> queueing.retryOnceSetUp(group, help.engine)
                                ChapterWorkFailureHelp.Retry, null ->
                                    host.scope.launch { feature.retry(group.map { it.id }) }
                            }
                        }
                ChapterWorkAction.DELETE_RESULTS -> host.deletion.askResults(
                    items.filter { statuses[it.id] == EntryChapterWorkStatus.Done },
                    presentation,
                )
            }
        }
    }
}

/** Chapters' statuses for each kind of work; a chapter with none for a kind is neither done nor queued for it. */
@Immutable
class ChapterWorkStatuses(private val byKind: Map<EntryChapterWorkKind, Map<Long, EntryChapterWorkStatus>>) {
    fun of(kind: EntryChapterWorkKind): Map<Long, EntryChapterWorkStatus> = byKind[kind].orEmpty()

    /** These statuses with [other]'s over them where both name a chapter for one kind. */
    operator fun plus(other: ChapterWorkStatuses): ChapterWorkStatuses =
        ChapterWorkStatuses((byKind.keys + other.byKind.keys).associateWith { of(it) + other.of(it) })

    companion object {
        val None = ChapterWorkStatuses(emptyMap())
    }
}
