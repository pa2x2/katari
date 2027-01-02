package app.katari.entry.interactions.anime.download

import app.katari.core.common.storage.replaceAtomically
import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.entry.interactions.anime.download.AnimeDownloadManager.Companion.TMP_DIR_SUFFIX
import app.katari.entry.interactions.anime.download.model.EpisodePackage
import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.SourceDirNames
import app.katari.entry.interactions.download.legacySourceDirRenames
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Contextual
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.core.common.storage.StorageFileUriSerializer
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.storage.service.StorageManager
import java.io.File
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalSerializationApi::class)
internal class AnimeDownloadCache(
    private val directories: AppPrivateDirectories,
    files: StorageFileResolver,
    private val provider: AnimeDownloadProvider,
    private val sourceManager: SourceManager,
    private val catalogueFeature: () -> EntryCatalogueFeature,
    private val storageManager: StorageManager,
    private val scope: CoroutineScope,
) {

    private val protoBuf = ProtoBuf {
        serializersModule = SerializersModule { contextual(StorageFile::class, StorageFileUriSerializer(files)) }
    }

    private val _changes: Channel<Unit> = Channel(Channel.UNLIMITED)
    val changes = _changes.receiveAsFlow()
        .onStart { emit(Unit) }
        .shareIn(scope, SharingStarted.Lazily, 1)

    private val renewInterval = 1.hours.inWholeMilliseconds

    @Volatile
    private var lastRenew = 0L
    private var renewalJob: Job? = null
    private val initJob: Job

    private val _isInitializing = MutableStateFlow(false)
    val isInitializing = _isInitializing
        .debounce(1000L)
        .stateIn(scope, SharingStarted.WhileSubscribed(), false)

    private val diskCacheFile: File
        get() = File(directories.cache.toFile(), "anime_dl_index_cache_v1")

    private val rootDownloadsDirMutex = Mutex()

    @Volatile
    private var rootDownloadsDir = AnimeRootDirectory()

    init {
        initJob = scope.launch {
            rootDownloadsDirMutex.withLock {
                try {
                    if (diskCacheFile.exists()) {
                        rootDownloadsDir = protoBuf.decodeFromByteArray(diskCacheFile.readBytes())
                        lastRenew = System.currentTimeMillis()
                    }
                } catch (e: Throwable) {
                    logcat(LogPriority.ERROR, e) { "Failed to initialize anime download cache from disk cache" }
                    diskCacheFile.delete()
                }
            }
        }

        storageManager.changes
            .onEach { invalidateCache() }
            .launchIn(scope)
    }

    fun isEpisodeDownloaded(
        episodeName: String,
        episodeUrl: String,
        animeTitle: String,
        sourceId: Long,
        skipCache: Boolean = false,
    ): Boolean {
        if (skipCache) {
            val source = sourceManager.getOrStub(sourceId)
            return provider.findEpisodePackage(episodeName, episodeUrl, animeTitle, source) is EpisodePackage.Playable
        }
        return getEpisodeState(episodeName, episodeUrl, animeTitle, sourceId) == EntryDownloadState.DOWNLOADED
    }

    /** Whether the episode is downloaded, and its download whole; its place in the queue isn't known here. */
    fun getEpisodeState(
        episodeName: String,
        episodeUrl: String,
        animeTitle: String,
        sourceId: Long,
    ): EntryDownloadState {
        renewCache()
        return findAnimeDir(animeTitle, sourceId)?.stateOf(episodeName, episodeUrl) ?: EntryDownloadState.NOT_DOWNLOADED
    }

    /** As [getEpisodeState] for each of [episodes] with a download, by id; all are of the anime titled [animeTitle]. */
    fun getEpisodeStates(
        episodes: List<EntryChapter>,
        animeTitle: String,
        sourceId: Long,
    ): Map<Long, EntryDownloadState> {
        renewCache()

        val animeDir = findAnimeDir(animeTitle, sourceId)?.takeUnless { it.isEmpty } ?: return emptyMap()
        return buildMap {
            episodes.forEach { episode -> animeDir.stateOf(episode.name, episode.url)?.let { put(episode.id, it) } }
        }
    }

    private fun findAnimeDir(animeTitle: String, sourceId: Long): AnimeTitleDirectory? =
        rootDownloadsDir.sourceDirs[sourceId]?.animeDirs?.get(provider.getAnimeDirName(animeTitle))

    private fun AnimeTitleDirectory.stateOf(episodeName: String, episodeUrl: String): EntryDownloadState? {
        val names = provider.getValidEpisodeDirNames(episodeName, episodeUrl)
        return when {
            names.any { it in episodeDirs } -> EntryDownloadState.DOWNLOADED
            names.any { it in damagedDirs } -> EntryDownloadState.DAMAGED
            else -> null
        }
    }

    /** The episode's download, read from its folder now. One that turns out damaged is known as such from then on. */
    fun openEpisode(episode: EntryChapter, animeTitle: String, source: UnifiedSource): EpisodePackage? {
        val found = provider.findEpisodePackage(episode.name, episode.url, animeTitle, source)
        // Not waited for, since a scan of every download may hold the lock
        if (found is EpisodePackage.Damaged) scope.launch { markDamaged(found.directoryName, animeTitle, source.id) }
        return found
    }

    private suspend fun markDamaged(episodeDirName: String, animeTitle: String, sourceId: Long) {
        rootDownloadsDirMutex.withLock {
            val animeDir = findAnimeDir(animeTitle, sourceId) ?: return
            if (episodeDirName in animeDir.damagedDirs) return
            animeDir.episodeDirs -= episodeDirName
            animeDir.damagedDirs += episodeDirName
        }

        notifyChanges()
    }

    fun getTotalDownloadCount(): Int {
        renewCache()
        return rootDownloadsDir.sourceDirs.values.sumOf { sourceDir ->
            sourceDir.animeDirs.values.sumOf { animeDir -> animeDir.episodeDirs.size }
        }
    }

    /** Whether anything is stored in [anime]'s download folder, downloads of episodes it no longer has included. */
    fun hasDownloads(anime: Entry): Boolean {
        renewCache()
        val animeDirs = rootDownloadsDir.sourceDirs[anime.source]?.animeDirs
        if (animeDirs.isNullOrEmpty()) return false
        return animeDirs[provider.getAnimeDirName(anime.downloadFolderTitle)]?.isEmpty == false
    }

    /** Returns those of [animes] that [hasDownloads]. */
    fun filterWithDownloads(animes: List<Entry>): List<Entry> {
        renewCache()
        val sourceDirs = rootDownloadsDir.sourceDirs
        return animes.filter { anime ->
            val animeDirs = sourceDirs[anime.source]?.animeDirs
            // Building the directory name is the costly part, so it's skipped for sources without downloads
            !animeDirs.isNullOrEmpty() &&
                animeDirs[provider.getAnimeDirName(anime.downloadFolderTitle)]?.isEmpty == false
        }
    }

    suspend fun addEpisode(episodeDirName: String, animeFolder: StorageFile, anime: Entry) {
        addEpisodes(setOf(episodeDirName), animeFolder, anime)
    }

    suspend fun addEpisodes(episodeDirNames: Set<String>, animeFolder: StorageFile, anime: Entry) {
        if (episodeDirNames.isEmpty()) return
        rootDownloadsDirMutex.withLock {
            var sourceDir = rootDownloadsDir.sourceDirs[anime.source]
            if (sourceDir == null) {
                val source = sourceManager.get(anime.source) ?: return
                val sourceFolder = provider.findSourceDirs(source).firstOrNull() ?: return
                sourceDir = AnimeSourceDirectory(sourceFolder)
                rootDownloadsDir.sourceDirs += anime.source to sourceDir
            }

            val animeDirName = provider.getAnimeDirName(anime.downloadFolderTitle)
            var animeDir = sourceDir.animeDirs[animeDirName]
            if (animeDir == null) {
                animeDir = AnimeTitleDirectory(animeFolder)
                sourceDir.animeDirs += animeDirName to animeDir
            }

            animeDir.episodeDirs += episodeDirNames
            animeDir.damagedDirs -= episodeDirNames
        }

        notifyChanges()
    }

    suspend fun removeEpisodes(episodes: List<EntryChapter>, anime: Entry) {
        removeEpisodeDirs(episodes.flatMapTo(HashSet()) { provider.getValidEpisodeDirNames(it.name, it.url) }, anime)
    }

    /** Removes the downloads of [anime] stored under [episodeDirNames] from this cache. */
    suspend fun removeEpisodeDirs(episodeDirNames: Set<String>, anime: Entry) {
        rootDownloadsDirMutex.withLock {
            val sourceDir = rootDownloadsDir.sourceDirs[anime.source] ?: return
            val animeDir = sourceDir.animeDirs[provider.getAnimeDirName(anime.downloadFolderTitle)] ?: return
            animeDir.episodeDirs -= episodeDirNames
            animeDir.damagedDirs -= episodeDirNames
        }

        notifyChanges()
    }

    suspend fun removeAnime(anime: Entry) {
        rootDownloadsDirMutex.withLock {
            val sourceDir = rootDownloadsDir.sourceDirs[anime.source] ?: return
            sourceDir.animeDirs -= provider.getAnimeDirName(anime.downloadFolderTitle)
        }

        notifyChanges()
    }

    fun invalidateCache() {
        lastRenew = 0L
        renewalJob?.cancel()
        renewCache(deleteDiskCache = true)
    }

    private fun renewCache(deleteDiskCache: Boolean = false) {
        if (lastRenew + renewInterval >= System.currentTimeMillis() || renewalJob?.isActive == true) {
            return
        }

        renewalJob = scope.launchIO {
            // The disk index is older than this scan and would replace it if read afterwards
            initJob.join()
            if (deleteDiskCache) diskCacheFile.delete()

            if (lastRenew == 0L) {
                _isInitializing.emit(true)
            }

            var sourceDirNames = emptyMap<Long, SourceDirNames>()
            withTimeoutOrNull(30.seconds) {
                catalogueFeature().isInitialized.first { it }
                // A source whose extension is uninstalled or can't load keeps its downloads, which play without it
                val missingSources = sourceManager.getStubSources().filter { it.name.isNotBlank() }
                sourceDirNames = provider.getSourceDirNames(catalogueFeature().sources()) +
                    missingSources.associate { it.id to provider.getSourceDirNames(it) }
            }

            rootDownloadsDirMutex.withLock {
                val folders = storageManager.getDownloadsDirectory()?.listFiles().orEmpty()
                    .filter { it.isDirectory && !it.name.isNullOrBlank() }
                    .associateByTo(sortedMapOf(String.CASE_INSENSITIVE_ORDER)) { it.name!! }
                legacySourceDirRenames(folders.keys, sourceDirNames.values).forEach { (legacyName, currentName) ->
                    val renamed = folders.getValue(legacyName).renameTo(currentName)
                    if (renamed != null) {
                        folders.remove(legacyName)
                        folders[currentName] = renamed
                    } else {
                        logcat(LogPriority.ERROR) {
                            "Failed to rename legacy anime source download folder: $legacyName"
                        }
                    }
                }

                val foldersBySource = sourceDirNames
                    .mapValues { (_, names) -> names.all.mapNotNull { folders[it] } }
                    .filterValues { it.isNotEmpty() }

                // A legacy folder shared by several sources is listed once, and they share its titles
                val animeDirsByFolder = foldersBySource.values.flatten().distinctBy { it.name!!.lowercase() }
                    .map { folder -> async { folder.name!!.lowercase() to listAnimeDirs(folder) } }
                    .awaitAll()
                    .toMap()

                val sourceDirs = foldersBySource.mapValues { (_, sourceFolders) ->
                    // Titles in the current folder take the place of same-named ones in the legacy folder
                    val animeDirs = sourceFolders.asReversed()
                        .flatMap { animeDirsByFolder.getValue(it.name!!.lowercase()).toList() }
                        .toMap()
                    AnimeSourceDirectory(sourceFolders.first(), animeDirs)
                }

                rootDownloadsDir = AnimeRootDirectory(sourceDirs)
            }

            _isInitializing.emit(false)
        }.also {
            it.invokeOnCompletion { exception ->
                if (exception != null && exception !is CancellationException) {
                    logcat(LogPriority.ERROR, exception) { "AnimeDownloadCache: failed to create cache" }
                }
                // A cancelled renewal (e.g. from invalidateCache) must not hold off the one replacing it
                if (exception !is CancellationException) lastRenew = System.currentTimeMillis()
                notifyChanges()
            }
        }

        notifyChanges()
    }

    private fun listAnimeDirs(sourceFolder: StorageFile): Map<String, AnimeTitleDirectory> {
        return sourceFolder.listFiles().orEmpty()
            .filter { it.isDirectory && !it.name.isNullOrBlank() }
            .associate { animeFolder ->
                provider.recoverEpisodePackages(animeFolder)
                val episodeDirs = mutableSetOf<String>()
                val damagedDirs = mutableSetOf<String>()
                animeFolder.listFiles().orEmpty().forEach {
                    val name = it.name
                    if (
                        name.isNullOrBlank() ||
                        name.endsWith(TMP_DIR_SUFFIX) ||
                        name.endsWith(AnimeDownloadProvider.BACKUP_DIR_SUFFIX) ||
                        !it.isDirectory
                    ) {
                        return@forEach
                    }
                    when (provider.readEpisodePackage(it)) {
                        is EpisodePackage.Playable -> episodeDirs += name
                        is EpisodePackage.Damaged -> damagedDirs += name
                        null -> Unit
                    }
                }
                animeFolder.name!! to AnimeTitleDirectory(animeFolder, episodeDirs, damagedDirs)
            }
    }

    private fun notifyChanges() {
        scope.launchNonCancellable {
            _changes.send(Unit)
        }
        updateDiskCache()
    }

    private var updateDiskCacheJob: Job? = null

    private fun updateDiskCache() {
        updateDiskCacheJob?.cancel()
        updateDiskCacheJob = scope.launchIO {
            delay(1000)
            val bytes = rootDownloadsDirMutex.withLock {
                protoBuf.encodeToByteArray(rootDownloadsDir)
            }
            ensureActive()
            try {
                replaceAtomically(diskCacheFile.toPath(), bytes)
            } catch (e: Throwable) {
                logcat(LogPriority.ERROR, e) { "Failed to write anime download disk cache file" }
            }
        }
    }
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
private class AnimeRootDirectory(
    // Number 1 held the downloads folder in index files written before
    @ProtoNumber(2)
    @Volatile
    var sourceDirs: Map<Long, AnimeSourceDirectory> = mapOf(),
)

@Serializable
private class AnimeSourceDirectory(
    @Contextual
    val dir: StorageFile?,
    @Volatile
    var animeDirs: Map<String, AnimeTitleDirectory> = mapOf(),
)

@Serializable
private class AnimeTitleDirectory(
    @Contextual
    val dir: StorageFile?,
    // Replaced rather than changed in place, so the lock-free lookups always read a consistent set
    @Volatile
    var episodeDirs: Set<String> = emptySet(),
    @Volatile
    var damagedDirs: Set<String> = emptySet(),
) {
    val isEmpty: Boolean get() = episodeDirs.isEmpty() && damagedDirs.isEmpty()
}
