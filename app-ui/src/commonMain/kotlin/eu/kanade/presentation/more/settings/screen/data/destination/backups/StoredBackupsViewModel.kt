package eu.kanade.presentation.more.settings.screen.data.destination.backups

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.data.backup.destination.BackupDeliveries
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinations
import eu.kanade.tachiyomi.data.backup.destination.StoredBackup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.core.common.storage.openInputStream
import tachiyomi.core.common.storage.openOutputStream
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.storage.DocumentUri
import java.io.IOException

/** How listing one holder's backups went. */
@Immutable
sealed interface BackupListLoad {
    data object Loading : BackupListLoad

    data class Failed(val message: String) : BackupListLoad

    data class Loaded(val backups: List<StoredBackup>) : BackupListLoad
}

/**
 * The backups each holder has, for Restore backup and each destination's page ([BackupListsPage]). Each holder is listed on its own (D019), so a slow or unreachable one never holds up the others.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class StoredBackupsViewModel(
    private val destinations: BackupDestinations,
    private val deliveries: BackupDeliveries,
    private val files: StorageFileResolver,
) : ViewModel() {
    val loads: StateFlow<Map<String, BackupListLoad>>
        field = MutableStateFlow<Map<String, BackupListLoad>>(emptyMap())

    /** The backup being downloaded for the person, by its destination's name for it; null while none is. */
    val fetching: StateFlow<String?>
        field = MutableStateFlow<String?>(null)

    /** Lists [holderId]'s backups unless they are listed or being listed. */
    fun load(holderId: String) {
        if (loads.value[holderId].let { it is BackupListLoad.Loaded || it == BackupListLoad.Loading }) return
        reload(holderId)
    }

    /** Drops what was listed of a destination that is no longer set up, so it is listed again once it is. */
    fun forget(holderId: String) {
        loads.update { it - holderId }
    }

    fun reload(holderId: String) {
        val holder = destinations.holder(holderId) ?: return
        loads.update { it + (holderId to BackupListLoad.Loading) }
        viewModelScope.launch {
            val load = try {
                BackupListLoad.Loaded(holder.backups())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Couldn't list the backups of $holderId" }
                BackupListLoad.Failed(e.message ?: e::class.simpleName.orEmpty())
            }
            loads.update { it + (holderId to load) }
        }
    }

    /** A document restoring can read [backup] from; throws when the destination can't give it. */
    suspend fun fetch(holderId: String, backup: StoredBackup): DocumentUri {
        val holder = checkNotNull(destinations.holder(holderId))
        fetching.value = backup.id
        return try {
            holder.fetch(backup)
        } finally {
            fetching.value = null
        }
    }

    /** Copies [backup] into the [target] document the person picked. */
    suspend fun saveCopy(holderId: String, backup: StoredBackup, target: DocumentUri) {
        val source = fetch(holderId, backup)
        withContext(Dispatchers.IO) {
            val from = files.fromUri(source.value) ?: throw IOException()
            val to = files.fromUri(target.value) ?: throw IOException()
            to.openOutputStream().use { output -> from.openInputStream().use { it.copyTo(output) } }
        }
    }

    suspend fun delete(holderId: String, backup: StoredBackup) {
        deliveries.delete(holderId, backup)
        reload(holderId)
    }
}
