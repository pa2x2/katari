package app.katari.entry.interactions.reader.navigation

import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.EntryChildProgressRequest
import app.katari.entry.interactions.child.EntryChildProgressResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.headline
import tachiyomi.domain.entry.service.areInSeveralLanguages

data class EntryReaderNavigationPresentation(
    val chapters: List<EntryChapter>,
    val progressLabels: Map<Long, EntryChildProgressLabel>,
) {
    private val severalLanguages = chapters.areInSeveralLanguages()
    private val severalGroups = chapters.mapNotNullTo(hashSetOf(), EntryChapter::scanlator).size > 1

    /** Top-level row for one reader chapter, carrying its live status and progress label. */
    fun <T> chapterRow(chapter: EntryChapter, item: T): EntryReaderNavigationRow<T> {
        val headline = chapter.headline
        return EntryReaderNavigationRow(
            item = item,
            title = headline.title,
            number = headline.number,
            read = chapter.read,
            bookmark = chapter.bookmark,
            progressLabel = progressLabels[chapter.id],
            language = chapter.language.takeIf { severalLanguages },
            scanlator = chapter.scanlator.takeIf { severalGroups },
            hasMusic = chapter.hasMusic,
        )
    }
}

class EntryReaderNavigationPresenter(
    private val getEntryWithChapters: GetEntryWithChapters,
    private val childListFeature: EntryChildListFeature,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(
        entry: Entry,
        readingOrder: List<EntryChapter>,
    ): Flow<EntryReaderNavigationPresentation> {
        return getEntryWithChapters.subscribe(entry)
            .map { (_, latestChapters) ->
                val latestById = latestChapters.associateBy(EntryChapter::id)
                readingOrder.map { chapter -> latestById[chapter.id] ?: chapter }
            }
            .distinctUntilChanged()
            .flatMapLatest { chapters ->
                val request = EntryChildProgressRequest(entry = entry, chapters = chapters)
                val labels = when (val result = childListFeature.progressLabels(request)) {
                    is EntryChildProgressResult.Available -> result.labels
                    is EntryChildProgressResult.Inapplicable -> flowOf(emptyMap())
                }
                labels.map { EntryReaderNavigationPresentation(chapters, it) }
            }
    }
}
