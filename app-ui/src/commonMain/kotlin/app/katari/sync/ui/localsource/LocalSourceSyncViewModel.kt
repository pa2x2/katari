package app.katari.sync.ui.localsource

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.metro.AppCoroutineScope
import app.katari.sync.client.localsource.LocalTitleChoices
import app.katari.sync.client.localsource.LocalTitleSizes
import app.katari.sync.client.localsource.LocalTitlesSize
import app.katari.sync.client.localsource.LocalTypeOnServer
import app.katari.sync.client.localsource.keep.LocalTitleKeeping
import app.katari.sync.client.localsource.send.LocalSendingProgress
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.part.SyncChoiceChanges
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.ui.page.LocalSourceUse
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.source.local.download.LocalChapterDownloads

/**
 * Whether the local source's titles sync here, which this device sends and what it keeps of the server's files, for the
 * Local source page and the Sync page's row. Changes run in the app's scope: turning it on takes in what the account
 * has, which leaving the page mustn't stop.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class LocalSourceSyncViewModel(
    private val changes: SyncChoiceChanges,
    private val titles: LocalTitleChoices,
    private val keeping: LocalTitleKeeping,
    private val downloads: LocalChapterDownloads,
    private val storage: StorageManager,
    sizes: LocalTitleSizes,
    progress: LocalSendingProgress,
    preferences: SyncPreferences,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {
    internal val use: StateFlow<LocalSourceUse> = combine(
        preferences.choicesChanges(),
        sizes.onServer(),
        progress.changes(),
    ) { choices, onServer, sending -> LocalSourceUse(choices.syncs(DataGroup.LOCAL_SOURCE), onServer, sending) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(),
            LocalSourceUse(preferences.choices().syncs(DataGroup.LOCAL_SOURCE), onServer = null, sending = null),
        )

    /** How much each type's titles here take; null for a type until its titles are known. */
    val sizes: StateFlow<Map<EntryType, LocalTitlesSize>> =
        sizes.byType().stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyMap())

    /** The types whose titles this device sends. */
    val typesSent: StateFlow<Set<EntryType>> = preferences.localTypesSentChanges()
        .stateIn(viewModelScope, SharingStarted.Eagerly, preferences.localTypesSent())

    /** What the server has of each type's titles from here. */
    val onServer: StateFlow<Map<EntryType, LocalTypeOnServer>> =
        titles.onServerByType().stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyMap())

    internal val filesHere: StateFlow<LocalFilesHere?> = combine(sizes.downloaded(), keeping.changes()) { size, kept ->
        LocalFilesHere(size, keepsEverything = kept.everything, freeBytes = freeBytes())
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    fun setSyncing(on: Boolean) {
        appScope.launchIO { changes.syncData(DataGroup.LOCAL_SOURCE, on) }
    }

    fun sendType(type: EntryType) {
        appScope.launchIO { titles.sendType(type) }
    }

    /** With [takesOff], those of its titles the server has go too, where the person didn't choose to keep one there. */
    fun stopSendingType(type: EntryType, takesOff: Boolean) {
        appScope.launchIO { if (takesOff) titles.takeTypeOff(type) else titles.stopSendingType(type) }
    }

    fun keepEverything(keeps: Boolean) {
        appScope.launchIO { if (keeps) keeping.keepEverything() else keeping.stopKeepingEverything() }
    }

    fun freeUpSpace() {
        appScope.launchIO { downloads.deleteUnkept() }
    }

    /** Of the storage every type's folder is in. */
    private fun freeBytes(): Long? =
        storage.getLocalSourceDirectory(EntryType.entries.first())?.availableBytes()?.takeIf { it >= 0 }
}
