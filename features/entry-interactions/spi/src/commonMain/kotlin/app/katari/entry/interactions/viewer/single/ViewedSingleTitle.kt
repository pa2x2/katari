package app.katari.entry.interactions.viewer.single

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.child.EntryRelatedEntriesFeature
import app.katari.entry.interactions.child.EntryRelatedEntriesLoadResult
import app.katari.entry.interactions.library.membership.EntryLibraryAddRequest
import app.katari.entry.interactions.library.membership.EntryLibraryAddResult
import app.katari.entry.interactions.library.membership.EntryLibraryCategorySelection
import app.katari.entry.interactions.library.membership.EntryLibraryDuplicatePolicy
import app.katari.entry.interactions.library.membership.EntryLibraryMembershipFeature
import app.katari.entry.interactions.library.membership.EntryLibraryRemovalQuestion
import app.katari.entry.interactions.library.membership.EntryLibraryRemovalResult
import app.katari.entry.interactions.presentation.EntryTypePresentationFeature
import app.katari.entry.ui.downloads.stayingDownloadsText
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.IsSingleTitle
import tachiyomi.domain.entry.model.Entry
import tachiyomi.presentation.core.i18n.pluralStringResource

/**
 * The title a viewer shows while that is always one chapter. The viewer then names no chapter and offers no way to
 * others, and adds the title to the library itself, as its details page may never have been open.
 */
class ViewedSingleTitle internal constructor(
    private val getEntry: GetEntry,
    private val isSingleTitle: IsSingleTitle,
    private val libraryMembership: EntryLibraryMembershipFeature,
    private val relatedEntries: EntryRelatedEntriesFeature,
    private val typePresentation: EntryTypePresentationFeature,
    private val scope: CoroutineScope,
) {
    private val mutableTitle = MutableStateFlow<Entry?>(null)
    private val mutableQuestion = MutableStateFlow<LibraryQuestion?>(null)
    private val mutableRelated = MutableStateFlow<RelatedTitles?>(null)
    private val leavingChannel = Channel<Leaving>(Channel.CONFLATED)
    private var follow: Job? = null
    private var relatedLoad: Job? = null

    /** The title as it is stored now; null while the viewer shows a series. */
    val title: StateFlow<Entry?> = mutableTitle

    /** What adding or removing the title waits for the person to answer. */
    val question: StateFlow<LibraryQuestion?> = mutableQuestion

    /** What the title's source relates to it, shown at its end; null until [loadRelated] has an answer. */
    val related: StateFlow<RelatedTitles?> = mutableRelated

    /** What the person picked at the title's end that takes them out of the viewer. */
    internal val leaving: Flow<Leaving> = leavingChannel.receiveAsFlow()

    /**
     * Takes up the [entry] the viewer opens and returns whether it is a single title. The viewer calls it before it
     * shows the entry, so nothing meant for a series shows first.
     */
    suspend fun open(entry: Entry): Boolean {
        val single = isSingleTitle.await(entry)
        if (mutableTitle.value?.id == entry.id && single) return true
        follow?.cancel()
        relatedLoad?.cancel()
        mutableRelated.value = null
        mutableTitle.value = entry.takeIf { single }
        if (single) follow = scope.launch { getEntry.subscribe(entry.id).collect { mutableTitle.value = it } }
        return single
    }

    /** Adds the title to the library, or asks before it leaves. */
    fun toggleLibrary() {
        val entry = title.value ?: return
        if (entry.favorite) {
            scope.launch {
                mutableQuestion.value = LibraryQuestion.Remove(entry, libraryMembership.askRemoval(listOf(entry)))
            }
        } else {
            add(EntryLibraryAddRequest(entry))
        }
    }

    fun addDespiteDuplicates(entry: Entry) {
        add(EntryLibraryAddRequest(entry, duplicatePolicy = EntryLibraryDuplicatePolicy.ALLOW))
    }

    fun addToCategories(entry: Entry, categoryIds: List<Long>) {
        add(
            EntryLibraryAddRequest(
                entry = entry,
                duplicatePolicy = EntryLibraryDuplicatePolicy.ALLOW,
                categorySelection = EntryLibraryCategorySelection.Selected(categoryIds),
            ),
        )
    }

    fun remove(asked: LibraryQuestion.Remove, removeDownloads: Boolean) {
        scope.launch {
            val result = libraryMembership.remove(asked.removal, removeDownloads)
            if (result is EntryLibraryRemovalResult.Failed) logcat(LogPriority.ERROR, result.cause)
        }
    }

    /** Asks the source for [related] titles as the end comes near; asked again after it failed. */
    fun loadRelated() {
        val entry = title.value ?: return
        if (related.value != null || relatedLoad?.isActive == true) return
        relatedLoad = scope.launch {
            try {
                mutableRelated.value = when (val result = relatedEntries.load(entry.id)) {
                    is EntryRelatedEntriesLoadResult.Loaded -> RelatedTitles(
                        entries = result.groups.flatMap {
                            it.entries
                        }.distinctBy(Entry::id).filter { it.id != entry.id },
                        orientation = result.orientation,
                    )
                    is EntryRelatedEntriesLoadResult.Unavailable -> null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Couldn't load the titles related to a finished one" }
            }
        }
    }

    /** What opening [entry] again is called, such as "Watch again". */
    internal fun againLabel(entry: Entry): StringResource =
        typePresentation.presentation(entry.type).presentation.openChildAgainLabel

    /** Offers to delete the downloads with the title; null where there are none. */
    @Composable
    internal fun alsoDeleteLabel(asked: LibraryQuestion.Remove): String? {
        val count = asked.removal.downloads.deletable
        if (count == 0) return null
        val presentation = typePresentation.presentation(asked.entry.type).presentation
        return pluralStringResource(presentation.alsoDeleteDownloadsPlural, count, count)
    }

    /** Says which downloads stay when the title goes; null where none do. */
    @Composable
    internal fun stayingDownloads(asked: LibraryQuestion.Remove): String? = stayingDownloadsText(
        sharing = asked.removal.downloads.sharing,
        staying = asked.removal.downloads.staying,
        titles = 1,
        stayForProfile = typePresentation.presentation(asked.entry.type).presentation.downloadsStayForProfilePlural,
    )

    internal fun openDetails() {
        leavingChannel.trySend(Leaving.ForDetails)
    }

    internal fun openRelated(entry: Entry) {
        leavingChannel.trySend(Leaving.ForRelated(entry.id))
    }

    fun dismissQuestion() {
        mutableQuestion.value = null
    }

    private fun add(request: EntryLibraryAddRequest) {
        scope.launch {
            when (val result = libraryMembership.add(request)) {
                is EntryLibraryAddResult.DuplicateCandidates ->
                    mutableQuestion.value =
                        LibraryQuestion.Duplicates(result.entry, result.candidates.map { it.entry.displayTitle })
                is EntryLibraryAddResult.CategorySelectionRequired ->
                    mutableQuestion.value =
                        LibraryQuestion.Categories(result.entry, result.categories, result.selectedCategoryIds)
                is EntryLibraryAddResult.Failed -> logcat(LogPriority.ERROR, result.cause)
                is EntryLibraryAddResult.Added,
                is EntryLibraryAddResult.AlreadyInLibrary,
                -> Unit
            }
        }
    }

    /** Titles in every group the source names, each once. */
    @Immutable
    data class RelatedTitles(val entries: List<Entry>, val orientation: EntryItemOrientation)

    internal sealed interface Leaving {
        data object ForDetails : Leaving

        data class ForRelated(val entryId: Long) : Leaving
    }

    sealed interface LibraryQuestion {
        val entry: Entry

        data class Categories(
            override val entry: Entry,
            val categories: List<Category>,
            val selectedIds: Set<Long>,
        ) : LibraryQuestion

        /** [titles] in the library that may be the same work. */
        data class Duplicates(override val entry: Entry, val titles: List<String>) : LibraryQuestion

        data class Remove(override val entry: Entry, val removal: EntryLibraryRemovalQuestion) : LibraryQuestion
    }
}
