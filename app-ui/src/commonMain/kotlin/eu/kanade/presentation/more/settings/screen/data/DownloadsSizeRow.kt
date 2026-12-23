package eu.kanade.presentation.more.settings.screen.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.presentation.kit.list.SettingsRow
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import tachiyomi.domain.storage.service.DownloadsSize
import tachiyomi.domain.storage.service.StorageLocationState
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.fileSize
import tachiyomi.presentation.core.i18n.stringResource

/** How much the downloads take, with nothing under its title while the storage location is not there to count in. */
@Composable
fun DownloadsSizeRow(modifier: Modifier = Modifier) {
    val size by metroViewModel<DownloadsSizeViewModel>().size.collectAsState()
    SettingsRow(
        title = stringResource(MR.strings.downloads),
        modifier = modifier,
        subtitle = size?.let {
            val bytes = fileSize(it.bytes)
            if (it.isCounting) stringResource(MR.strings.downloads_counting, bytes) else bytes
        },
    )
}

/** Counts the downloads once for each time their settings page opens, and again in another storage location. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class DownloadsSizeViewModel(storage: StorageManager) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    val size: StateFlow<DownloadsSize?> = storage.locationStates()
        .flatMapLatest { state ->
            when (state) {
                StorageLocationState.Ready, StorageLocationState.ReadOnly -> storage.downloadsSize()
                StorageLocationState.NotPicked, StorageLocationState.Gone -> flowOf(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)
}
