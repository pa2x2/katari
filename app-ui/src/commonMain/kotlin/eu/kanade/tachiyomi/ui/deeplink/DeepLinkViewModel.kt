package eu.kanade.tachiyomi.ui.deeplink

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.navigation.EntryOpenFeature
import app.katari.entry.interactions.source.EntryDeepLinkFeature
import app.katari.entry.interactions.source.EntryDeepLinkResolution
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.source.interactor.GetEnabledSources
import eu.kanade.tachiyomi.extension.SourceExtensionPackages
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.repository.SourceRepository

@AssistedInject
class DeepLinkViewModel(
    @Assisted private val query: String,
    @Assisted private val extensionFilter: String?,
    private val deepLinkFeature: EntryDeepLinkFeature,
    private val getEnabledSources: GetEnabledSources,
    private val sourceRepository: SourceRepository,
    private val extensionPackages: SourceExtensionPackages,
    private val entryOpenFeature: EntryOpenFeature,
    private val chapterRepository: EntryChapterRepository,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(query: String, extensionFilter: String?): DeepLinkViewModel
    }

    val state: StateFlow<State>
        field = MutableStateFlow<State>(State.Loading)

    private var sources = emptyList<Source>()

    init {
        viewModelScope.launchIO {
            sources = findSources()
            when (sources.size) {
                0 ->
                    state.value =
                        State.NoSource(site = deepLinkFeature.siteOf(query).takeIf { extensionFilter.isNullOrBlank() })
                1 -> resolve(sources.single())
                else -> showSources()
            }
        }
    }

    /**
     * The sources that recognise the link, or whose site it is on. Those turned off in Browse, such as the other languages of an extension
     * with a source for each, count only when no other one does.
     */
    private suspend fun findSources(): List<Source> {
        val recognising = deepLinkFeature.sourcesFor(query)
        val ids = if (extensionFilter.isNullOrBlank()) {
            recognising
        } else {
            recognising intersect extensionPackages.sourceIds(extensionFilter)
        }
        if (ids.isEmpty()) return emptyList()
        return getEnabledSources.subscribe().first().filter { it.id in ids && !it.isUsedLast }
            .ifEmpty { sourceRepository.getSources().first().filter { it.id in ids } }
    }

    fun open(source: Source) {
        state.value = State.Loading
        viewModelScope.launchIO { resolve(source) }
    }

    fun showSources() {
        state.value = State.Choosing(sources)
    }

    private suspend fun resolve(source: Source) {
        state.value = when (val resolution = deepLinkFeature.resolve(query, source.id)) {
            is EntryDeepLinkResolution.Resolved -> State.Result(resolution.entry, resolution.childId)
            EntryDeepLinkResolution.SeveralFound -> State.SeveralFound(source)
            EntryDeepLinkResolution.NothingFound -> State.NotOpened(
                source,
                cause = null,
                hasOtherSources =
                sources.size > 1,
            )
            is EntryDeepLinkResolution.Failed ->
                State.NotOpened(source, resolution.cause, hasOtherSources = sources.size > 1)
        }
    }

    fun canOpen(entry: Entry): Boolean = entryOpenFeature.isApplicable(entry.type)

    suspend fun getChapter(chapterId: Long): EntryChapter? = chapterRepository.getChapterById(chapterId)

    fun open(context: PlatformContext, entry: Entry, chapter: EntryChapter) {
        val _ = entryOpenFeature.open(context, entry, chapter)
    }

    @Immutable
    sealed interface State {
        data object Loading : State

        /** No source opens the link, which is on [site]; null when it isn't a web address or only one extension was asked. */
        data class NoSource(val site: String?) : State

        data class Choosing(val sources: List<Source>) : State

        /** [source] has several titles for the link, to pick from in its search. */
        data class SeveralFound(val source: Source) : State

        /** [source] was asked for the link but failed with [cause], or found nothing there when it is null. */
        data class NotOpened(val source: Source, val cause: Throwable?, val hasOtherSources: Boolean) : State

        data class Result(val entry: Entry, val chapterId: Long? = null) : State
    }
}
