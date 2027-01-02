package tachiyomi.domain.storage.service

import app.katari.localtitle.file.titlesFolder
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import tachiyomi.core.common.storage.MediaScanner
import tachiyomi.core.common.storage.OwnFolder
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.StorageFileResolver
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.seconds

/**
 * The [StorageFolders] in the storage location the user picked. Each is made when the location lacks it; every one is
 * null until a location is picked, while it is no folder, or when it can't be made there. Where the device has no
 * folder picker, the location is a folder the app makes for itself.
 */
class StorageManager(
    private val files: StorageFileResolver,
    private val mediaScanner: MediaScanner?,
    private val storagePreferences: StoragePreferences,
    private val ownFolder: OwnFolder?,
    scope: CoroutineScope,
) {

    @Volatile
    private var location: PickedLocation? = null

    /** False where the device has no folder picker, so the storage location is the app's to make and stays as it is. */
    val canPickLocation: Boolean = ownFolder == null

    private val _changes: Channel<Unit> = Channel(Channel.UNLIMITED)

    /** Sends when the user picks another storage location, after its folders are made. */
    val changes = _changes.receiveAsFlow()
        .shareIn(scope, SharingStarted.Lazily, 1)

    init {
        storagePreferences.baseStorageDirectory.changes()
            .drop(1)
            .distinctUntilChanged()
            .onEach {
                storagePreferences.downloadsSize.delete()
                makeFolders()
                _changes.send(Unit)
            }
            .launchIn(scope)
        if (ownFolder != null) scope.launch(Dispatchers.IO) { settleIn(ownFolder) }
    }

    private fun makeFolders() {
        val parent = baseDir() ?: return
        parent.createDirectory(StorageFolders.AUTOMATIC_BACKUPS)
        EntryType.entries.forEach { parent.createDirectory(it.titlesFolder) }
        parent.createDirectory(StorageFolders.DOWNLOADS)?.let({ mediaScanner?.exclude(it) })
    }

    fun getAutomaticBackupsDirectory(): StorageFile? = baseDir()?.createDirectory(StorageFolders.AUTOMATIC_BACKUPS)

    fun getDownloadsDirectory(): StorageFile? = baseDir()?.createDirectory(StorageFolders.DOWNLOADS)

    fun getLocalSourceDirectory(type: EntryType): StorageFile? =
        baseDir()?.createDirectory(type.titlesFolder)

    /**
     * Asks the storage about the location the user picked, so it is current also after the folder was removed or made
     * read-only while the app runs. The app's own folder is made here, also again once it was removed.
     */
    fun locationState(): StorageLocationState {
        ownFolder?.let(::settleIn)
        return pickedLocationState()
    }

    private fun pickedLocationState(): StorageLocationState =
        storagePreferences.pickedStorageDirectory()?.let(::stateOf) ?: StorageLocationState.NotPicked

    private fun settleIn(folder: OwnFolder) {
        val state = pickedLocationState()
        if (state != StorageLocationState.NotPicked && state != StorageLocationState.Gone) return
        storagePreferences.baseStorageDirectory.set(folder.make() ?: return)
        // One made again at its old address is no change of location
        makeFolders()
    }

    /** Whether the app could keep its files in the folder at [uri], which the user is about to pick. */
    fun stateOf(uri: String): StorageLocationState {
        val folder = files.fromUri(uri)?.takeIf { it.isDirectory } ?: return StorageLocationState.Gone
        return if (folder.canWrite()) StorageLocationState.Ready else StorageLocationState.ReadOnly
    }

    /** The [locationState] now, again whenever a location is picked, and as it changes while collected. */
    fun locationStates(): Flow<StorageLocationState> = storagePreferences.pickedStorageDirectoryChanges()
        .distinctUntilChanged()
        .flatMapLatest {
            flow {
                while (true) {
                    emit(locationState())
                    delay(LOCATION_CHECK_INTERVAL)
                }
            }.distinctUntilChanged()
        }
        .flowOn(Dispatchers.IO)

    /**
     * Counts what the downloads folder holds, which takes a while for a big one. The size from last time stands in until
     * then; without one, the count so far does.
     */
    fun downloadsSize(): Flow<DownloadsSize> = flow {
        val last = storagePreferences.downloadsSize.get()
        if (last >= 0) emit(DownloadsSize(last, isCounting = false))
        var counted = 0L
        val folders = ArrayDeque(listOfNotNull(getDownloadsDirectory()))
        while (folders.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            folders.removeLast().listWithDetails().forEach { listed ->
                if (listed.isDirectory) folders += listed.file else counted += listed.length
            }
            if (last < 0) emit(DownloadsSize(counted, isCounting = true))
        }
        storagePreferences.downloadsSize.set(counted)
        emit(DownloadsSize(counted, isCounting = false))
    }
        .conflate()
        .flowOn(Dispatchers.IO)

    // Opening a picked document folder asks its provider, so the folder is kept while the location stays the same. A
    // location that is no folder isn't kept, so it is found once it is back, such as a removed SD card.
    private fun baseDir(): StorageFile? {
        val uri = storagePreferences.pickedStorageDirectory() ?: return null
        location?.takeIf { it.uri == uri }?.let { return it.folder }
        val folder = files.fromUri(uri)?.takeIf { it.isDirectory } ?: return null
        location = PickedLocation(uri, folder)
        return folder
    }

    private class PickedLocation(val uri: String, val folder: StorageFile)

    private companion object {
        // Neither platform tells when the folder goes, so it is asked for at an interval
        val LOCATION_CHECK_INTERVAL = 5.seconds
    }
}
