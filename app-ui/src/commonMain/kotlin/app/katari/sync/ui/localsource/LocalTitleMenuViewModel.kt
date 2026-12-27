package app.katari.sync.ui.localsource

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.metro.AppCoroutineScope
import app.katari.localtitle.LocalTitleKey
import app.katari.sync.client.kind.localtitle.id
import app.katari.sync.client.localsource.LocalTitleChoice
import app.katari.sync.client.localsource.LocalTitleChoices
import app.katari.sync.client.localsource.LocalTitleDeletion
import app.katari.sync.client.localsource.LocalTitleLoss
import app.katari.sync.client.localsource.keep.LocalTitleKeeping
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.source.local.server.KeptBy
import tachiyomi.source.local.server.LocalTitlePlace
import tachiyomi.source.local.server.LocalTitlePlaces

/** What can be chosen of a title of the local source called [name] while it syncs. */
internal class LocalTitleOptions(
    val title: LocalTitleKey,
    val name: String,
    /** Null for one there is nothing to keep only here of: it isn't in the library, or no file here is the person's. */
    val choice: LocalTitleChoice?,
    /** Whether all its files are kept here; null where all are the person's, or the device keeps every title's. */
    val keepsFiles: Boolean?,
    /** What goes as it is deleted from the server; null while the server doesn't have it. */
    val loss: LocalTitleLoss?,
)

/** The choices for an open entry's title, for its menu; what is chosen runs on when its screen closes. */
@AssistedInject
class LocalTitleMenuViewModel(
    @Assisted entryId: Long,
    entries: EntryRepository,
    private val places: LocalTitlePlaces,
    private val choices: LocalTitleChoices,
    private val keeping: LocalTitleKeeping,
    private val deletion: LocalTitleDeletion,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(entryId: Long): LocalTitleMenuViewModel
    }

    /** Null for an entry of another source. */
    @OptIn(ExperimentalCoroutinesApi::class)
    internal val options: StateFlow<LocalTitleOptions?> = entries.getEntryByIdAsFlow(entryId)
        .map { entry ->
            (LocalTitleKey(entry.type, entry.url) to entry.displayTitle).takeIf { entry.source == LOCAL_SOURCE_ID }
        }
        .distinctUntilChanged()
        .flatMapLatest { named ->
            val (title, name) = named ?: return@flatMapLatest flowOf(null)
            optionsOf(entryId, title, name)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    private fun optionsOf(entryId: Long, title: LocalTitleKey, name: String): Flow<LocalTitleOptions> {
        val place = places.changes.map { it[title] }.distinctUntilChanged()
        return combine(place, choices.placeOf(entryId), lossOf(title, place)) { onServer, choice, loss ->
            LocalTitleOptions(
                title = title,
                name = name,
                choice = choice?.takeIf { places.hasOwnFiles(title) },
                keepsFiles = onServer?.takeIf { it.hasFilesOfOthers && it.keptBy != KeptBy.DEVICE }
                    ?.let { it.keptBy != null },
                loss = loss,
            )
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun lossOf(title: LocalTitleKey, place: Flow<LocalTitlePlace?>): Flow<LocalTitleLoss?> =
        place.map { it != null }.distinctUntilChanged()
            .flatMapLatest { isOnServer -> if (isOnServer) deletion.lossOf(title.id) else flowOf(null) }

    fun keepOnServer(title: LocalTitleKey) {
        appScope.launchIO { choices.keepOnServer(title.id) }
    }

    fun keepHere(title: LocalTitleKey) {
        appScope.launchIO { choices.keepHere(title.id) }
    }

    fun keepFiles(title: LocalTitleKey, keeps: Boolean) {
        appScope.launchIO { keeping.keep(title.id, keeps) }
    }

    /** Returns whether nothing of the title stays on this device. */
    fun delete(title: LocalTitleKey, ownFilesToo: Boolean): Boolean {
        val isGone = ownFilesToo || !places.hasOwnFiles(title)
        appScope.launchIO { deletion.delete(title.id, ownFilesToo) }
        return isGone
    }

    private companion object {
        const val STOP_TIMEOUT = 5_000L
    }
}
