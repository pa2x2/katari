package app.katari.sync.ui.localsource

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.metro.AppCoroutineScope
import app.katari.sync.client.localsource.LocalTitleChoices
import app.katari.sync.client.localsource.LocalTitleSizes
import app.katari.sync.client.localsource.LocalTitlesSize
import app.katari.sync.client.localsource.send.LocalSending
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.lang.launchIO

/**
 * Whether the local source's titles sync here and which this device sends, for the Local source page and the Sync page's
 * row. Changes run in the app's scope: turning it on takes in what the account has, which leaving the page mustn't stop.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class LocalSourceSyncViewModel(
    private val changes: SyncChoiceChanges,
    private val titles: LocalTitleChoices,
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
    val typesSent: StateFlow<Set<EntryType>> = preferences.localTypesKept.changes()
        .map { kept -> typesSent(kept) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, typesSent(preferences.localTypesKept.get()))

    fun setSyncing(on: Boolean) {
        appScope.launchIO { changes.syncData(DataGroup.LOCAL_SOURCE, on) }
    }

    fun sendType(type: EntryType, sends: Boolean) = titles.sendType(type, sends)

    private fun typesSent(kept: Set<String>) = EntryType.entries.filterTo(LinkedHashSet()) { it.name !in kept }
}
