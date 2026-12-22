package app.katari.entry.interactions.book.child

import app.katari.entry.interactions.book.state.hasPartialBookProgress
import app.katari.entry.interactions.child.EntryChildListRequest
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.EntryChildProgressRequest
import app.katari.entry.interactions.runtime.EntryChildListProcessor
import app.katari.entry.interactions.runtime.EntryChildProgressProcessor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.sortedForMergedDisplay
import tachiyomi.domain.entry.service.sortedForReading
import tachiyomi.i18n.*
import kotlin.math.roundToInt

internal class BookChildListProcessor(
    private val entryProgressRepository: EntryProgressRepository,
) : EntryChildListProcessor, EntryChildProgressProcessor {

    override fun sortedForReading(
        entry: Entry,
        chapters: List<EntryChapter>,
        memberIds: List<Long>,
        reading: MergedReading,
    ): List<EntryChapter> = chapters.sortedForReading(entry, reading, memberIds)

    override fun sortedForDisplay(request: EntryChildListRequest): List<EntryChapter> = with(request) {
        chapters.sortedForMergedDisplay(entry, reading, memberIds, allChapters)
    }

    override fun progressLabels(request: EntryChildProgressRequest): Flow<Map<Long, EntryChildProgressLabel>> {
        val stateFlows = request.memberIds.distinct().map(entryProgressRepository::getByEntryIdAsFlow)
        if (stateFlows.isEmpty()) return flowOf(emptyMap())

        return combine(stateFlows) { statesByMember ->
            val progressByChapterId = statesByMember
                .flatMap { it }
                .filter { it.chapterId != null }
                .groupBy { it.chapterId }
                .mapValues { (_, states) -> states.maxBy { it.locatorUpdatedAt } }
            request.chapters.mapNotNull { chapter ->
                if (chapter.read) return@mapNotNull null
                val progress = progressByChapterId[chapter.id] ?: return@mapNotNull null
                if (!progress.hasPartialBookProgress) return@mapNotNull null
                val label = progress.locator.progression?.let { progression ->
                    EntryChildProgressLabel.Resource(
                        resource = MR.strings.book_chapter_progress,
                        args = listOf((progression * 100).roundToInt().coerceIn(0, 100)),
                        fraction = progression.toFloat().coerceIn(0f, 1f),
                    )
                } ?: EntryChildProgressLabel.Resource(MR.strings.label_started)
                chapter.id to label
            }.toMap()
        }
    }
}
