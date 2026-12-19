package eu.kanade.tachiyomi.ui.browse.feed

import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueSourceResolution
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.source.model.CatalogListItem

/** The items of a feed of [sourceId], as their entries and release chapters are stored here. */
@AssistedInject
class FeedEntryItems(
    @Assisted private val sourceId: Long,
    private val getEntry: GetEntry,
    private val entryChapterRepository: EntryChapterRepository,
    catalogueFeature: EntryCatalogueFeature,
) : FeedItemSource<FeedListItem> {

    @AssistedFactory
    fun interface Factory {
        fun create(sourceId: Long): FeedEntryItems
    }

    val itemOrientation: EntryItemOrientation =
        (catalogueFeature.source(sourceId) as? EntryCatalogueSourceResolution.Available)?.source?.itemOrientation
            ?: EntryItemOrientation.VERTICAL

    fun item(entry: Entry, ref: FeedItemRef, chapters: List<EntryChapter> = emptyList()): FeedListItem {
        return FeedListItem(ref, CatalogListItem.EntryItem(entry, itemOrientation), chapters)
    }

    override suspend fun observeItems(refs: List<FeedItemRef>): Flow<List<FeedListItem>> {
        val entryIds = refs.map(FeedItemRef::id).distinct()
        val releaseEntryIds = refs.filter { it.chapterIds.isNotEmpty() }.map(FeedItemRef::id).distinct()
        val chapters = if (releaseEntryIds.isEmpty()) {
            flowOf(emptyList())
        } else {
            entryChapterRepository.getChaptersByEntryIds(releaseEntryIds)
        }
        return combine(getEntry.subscribe(entryIds), chapters) { entries, storedChapters ->
            val entriesById = entries.associateBy(Entry::id)
            val chaptersById = storedChapters.associateBy(EntryChapter::id)
            refs.mapNotNull { ref ->
                entriesById[ref.id]?.let { entry -> item(entry, ref, ref.chapterIds.mapNotNull(chaptersById::get)) }
            }
        }
    }

    override fun itemRef(item: FeedListItem): FeedItemRef = item.ref

    override fun isItemInLibrary(item: FeedListItem): Boolean = item.entry.favorite

    override suspend fun filterNonLibraryRefs(refs: List<FeedItemRef>): List<FeedItemRef> {
        val nonFavoriteIds = buildSet {
            refs.map { it.id }
                .distinct()
                .chunked(MAX_NON_FAVORITE_LOOKUP_SIZE)
                .forEach { chunk -> addAll(getEntry.awaitNonFavoriteIds(chunk)) }
        }
        return refs.filter { it.id in nonFavoriteIds }
    }

    companion object {
        private const val MAX_NON_FAVORITE_LOOKUP_SIZE = 900
    }
}
