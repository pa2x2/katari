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
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.storage.DocumentUri

/** How listing one destination's backups went. */
@Immutable
sealed interface BackupListLoad {
    data object Loading : BackupListLoad

    data class Failed(val message: String) : BackupListLoad

    data class Loaded(val backups: List<StoredBackup>) : BackupListLoad
}

/**
 * The backups each destination holds, for Restore backup and each destination's page ([BackupListsPage]). Each
 * destination is listed on its own (D019), so a slow or unreachable one never holds up the others.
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

    /** Lists [destinationId]'s backups unless they are listed or being listed. */
    fun load(destinationId: String) {
        if (loads.value[destinationId].let { it is BackupListLoad.Loaded || it == BackupListLoad.Loading }) return
        reload(destinationId)
    }

    /** Drops what was listed of a destination that is no longer set up, so it is listed again once it is. */
    fun forget(destinationId: String) {
        loads.update { it - destinationId }
    }

    fun reload(destinationId: String) {
        val destination = destinations[destinationId] ?: return
        loads.update { it + (destinationId to BackupListLoad.Loading) }
        viewModelScope.launch {
            val load = try {
                BackupListLoad.Loaded(destination.backups())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Couldn't list the backups of $destinationId" }
                BackupListLoad.Failed(e.message ?: e::class.simpleName.orEmpty())
            }
            loads.update { it + (destinationId to load) }
        }
    }

    /** A document restoring can read [backup] from; throws when the destination can't give it. */
    suspend fun fetch(destinationId: String, backup: StoredBackup): DocumentUri {
        val destination = checkNotNull(destinations[destinationId])
        fetching.value = backup.id
        return try {
            destination.fetch(backup)
        } finally {
            fetching.value = null
        }
    }

    /** Copies [backup] into the [target] document the person picked. */
    suspend fun saveCopy(destinationId: String, backup: StoredBackup, target: DocumentUri) {
        val source = fetch(destinationId, backup)
        withContext(Dispatchers.IO) {
            val from = checkNotNull(files.fromUri(source.value)) { "Can't open the backup" }
            val to = checkNotNull(files.fromUri(target.value)) { "Can't open the file" }
            to.openOutputStream().use { output -> from.openInputStream().use { it.copyTo(output) } }
        }
    }

    suspend fun delete(destinationId: String, backup: StoredBackup) {
        deliveries.delete(destinationId, backup)
        reload(destinationId)
    }
}
