package tachiyomi.source.local.server

import app.katari.core.metro.AppCoroutineScope
import app.katari.localtitle.LocalTitleKey
import app.katari.localtitle.chapter.chapterPlace
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTime

/**
 * Which files of the server's titles are on this device, kept at hand for lists and downloads, which ask for many
 * chapters at once. Android's storage would take seconds to say it each time.
 */
@Inject
@SingleIn(AppScope::class)
class LocalTitlePlaces(
    private val server: ServerTitles,
    private val fileSystem: LocalSourceFileSystem,
    storage: StorageManager,
    @AppCoroutineScope scope: CoroutineScope,
) {
    private val again = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** The titles to look at again though nothing about them changed on the server, all of them for null. */
    private val outdated = HashSet<LocalTitleKey?>()

    private val reading = Mutex()
    private val read = MutableStateFlow<Map<LocalTitleKey, LocalTitlePlace>?>(null)

    /** Titles the server doesn't have any more whose folder is still here, which may be about to go too. */
    private var leaving = emptySet<LocalTitleKey>()

    private val _gone = MutableSharedFlow<Unit>()

    /** Emits when nothing was left of a title the server had, neither there nor here. */
    val gone: Flow<Unit> = _gone.asSharedFlow()

    /** The titles the server has; empty until they were first looked at. */
    val titles: Map<LocalTitleKey, LocalTitlePlace> get() = read.value.orEmpty()

    /** [titles] once they were looked at, and again whenever they changed. */
    val changes: Flow<Map<LocalTitleKey, LocalTitlePlace>> = read.filterNotNull()

    /** Where the files lie that the server has and this device doesn't, of the titles that are to have them all here. */
    val missingOfKept: Flow<Map<LocalTitleKey, Set<String>>> = changes.map { titles ->
        titles.filterValues { it.keptBy != null }
            .mapValues { (_, place) -> place.missing().filter { it.sender == null }.mapTo(HashSet()) { it.path } }
            .filterValues { it.isNotEmpty() }
    }.distinctUntilChanged()

    init {
        scope.launch {
            merge(server.changes, storage.changes.map { noteOutdated(null) }, again).conflate().collect {
                val took = measureTime { read() }
                // Every file sync takes in counts as a change, thousands of them in a row
                delay(maxOf(LEAST_TIME_BETWEEN_LOOKS, took * PAUSE_PER_LOOK))
            }
        }
    }

    /** Where the chapter of a title of [type] at [url] is; null for one the server doesn't have, whose file is here. */
    fun chapter(type: EntryType, url: String): FilePlace? {
        val place = chapterPlace(type, url) ?: return null
        return titles[LocalTitleKey(type, place.titleFolder)]?.of(place.path)
    }

    /** The title of [type] that the chapter at [url] is one of; null for one the server doesn't have. */
    fun titleOf(type: EntryType, url: String): LocalTitlePlace? =
        chapterPlace(type, url)?.let { titles[LocalTitleKey(type, it.titleFolder)] }

    /** Whether the person put files of [title] on this device themselves; one the server doesn't have is only here. */
    fun hasOwnFiles(title: LocalTitleKey): Boolean = titles[title]?.hasOwnFiles ?: true

    /**
     * Whether files of [title] are here that open like downloads without counting as any: the person's own, and what came
     * while this device keeps every title's.
     */
    fun keepsFiles(title: LocalTitleKey): Boolean =
        hasOwnFiles(title) || titles[title]?.let { it.hasFilesHere && it.keptBy == KeptBy.DEVICE } == true

    /** Looks at the folder of [title] again, which may have changed under the app; at every one for null. */
    fun lookAgain(title: LocalTitleKey?) {
        noteOutdated(title)
        again.tryEmit(Unit)
    }

    /** Looks at the folder of [title], whose files just changed, before it returns. */
    suspend fun refresh(title: LocalTitleKey) = withContext(Dispatchers.IO) {
        reading.withLock {
            val listed = server.listed(title)
            val known = read.value
            if (known != null && listed != null) {
                read.value = known + (title to placeOf(listed, fileSystem.getTitleDirectory(title.type, title.folder)))
            } else {
                noteOutdated(title)
                readAll()
            }
        }
    }

    private fun noteOutdated(title: LocalTitleKey?) = synchronized(outdated) { val _ = outdated.add(title) }

    private suspend fun read() = withContext(Dispatchers.IO) { reading.withLock { readAll() } }

    private suspend fun readAll() {
        val outdated = synchronized(outdated) { outdated.toSet().also { outdated.clear() } }
        val before = titles.takeUnless { null in outdated }.orEmpty() - outdated.filterNotNull().toSet()
        val listed = server.list()
        val left = leaving + titles.keys - listed.mapTo(HashSet()) { it.key }
        val folders = (listed.map { it.key.type } + left.map { it.type }).distinct().associateWith { type ->
            fileSystem.getContents(type).titleDirectories.associate { it.name to it.file }
        }
        leaving = left.filterTo(HashSet()) { it.folder in folders.getValue(it.type) }
        read.value = listed.associate { title ->
            val directory = folders.getValue(title.key.type)[title.key.folder]
            val known = before[title.key]
            val isUnchanged = known != null && known.files == title.files &&
                known.keptBy == title.keptBy && known.hasFilesHere == (directory != null)
            title.key to if (isUnchanged) known else placeOf(title, directory)
        }
        if (leaving.size < left.size) _gone.emit(Unit)
    }

    private fun placeOf(title: ListedServerTitle, directory: StorageFile?): LocalTitlePlace {
        val here = if (directory == null) {
            emptySet()
        } else {
            title.files.groupBy { it.path.substringBeforeLast('/', missingDelimiterValue = "") }
                .flatMapTo(HashSet()) { (folder, files) ->
                    val names = (if (folder.isEmpty()) directory else fileSystem.findFile(directory, folder))
                        ?.listWithDetails()
                        .orEmpty()
                        .mapTo(HashSet()) { it.name }
                    files.map { it.path }.filter { it.substringAfterLast('/') in names }
                }
        }
        val hasFilesHere = here.isNotEmpty() || directory?.holdsFiles() == true
        return LocalTitlePlace(title.files, here, hasFilesHere, title.keptBy)
    }

    /** What came of a download so far isn't one: its name starts with a dot, as those the source leaves out do. */
    private fun StorageFile.holdsFiles(): Boolean = listWithDetails().any { listed ->
        !listed.name.orEmpty().startsWith('.') && (!listed.isDirectory || listed.file.holdsFiles())
    }

    private companion object {
        val LEAST_TIME_BETWEEN_LOOKS = 300.milliseconds

        /** How many times as long as a look took, which is seconds on a phone with a large library. */
        const val PAUSE_PER_LOOK = 4
    }
}

/** What of a title's [files] on the server is on this device. */
class LocalTitlePlace(
    val files: List<ServerTitleFile>,
    private val here: Set<String>,
    /** Whether the title's folder here holds files, which can be ones the server doesn't have. */
    val hasFilesHere: Boolean,
    /** Null while this device has only those of the files that were asked for. */
    val keptBy: KeptBy?,
) {
    private val byPath = files.associateBy { it.path }

    /** When this device first heard of the title, in epoch milliseconds. */
    val heardAt: Long get() = files.minOfOrNull { it.heardAt } ?: 0L

    fun isHere(path: String): Boolean = path in here

    /** Where the server's file at [path] is loaded from, another one for other content; null where it has none. */
    fun addressOf(path: String): String? = byPath[path]?.address

    /** Where the file at [path] is; null for one the server doesn't have. */
    fun of(path: String): FilePlace? {
        val file = byPath[path] ?: return null
        return when {
            !isHere(path) -> FilePlace.OnServer(file.size, file.sender)
            file.download != null -> FilePlace.Downloaded(file.size)
            else -> FilePlace.Own(sizeOfOther = file.size.takeIf { file.differsHere })
        }
    }

    /** A folder with none of the server's files in it holds others of the person's. */
    val hasOwnFiles: Boolean
        get() = hasFilesHere && (here.isEmpty() || here.any { byPath.getValue(it).download == null })

    /** The files that were downloaded to this device. */
    fun downloads(): List<ServerTitleFile> = files.filter { it.download != null && isHere(it.path) }

    /** The files that aren't on this device. */
    fun missing(): List<ServerTitleFile> = files.filterNot { isHere(it.path) }

    /** Whether there are files here or to come that the person didn't put on this device themselves. */
    val hasFilesOfOthers: Boolean get() = files.any { !isHere(it.path) || it.download != null }
}

/** Where a file of a title is that the server has. */
sealed interface FilePlace {
    /**
     * On this device, put there by the person. [sizeOfOther] is that of the server's own version, in bytes, where it has
     * another one: this device keeps its own.
     */
    data class Own(val sizeOfOther: Long?) : FilePlace

    data class Downloaded(val size: Long) : FilePlace

    /** Only on the server, or on the device [sender] while that one is still sending it. */
    data class OnServer(val size: Long, val sender: String?) : FilePlace
}
