package app.katari.entry.interactions.manga.page

import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.entry.interactions.manga.page.cache.CachedMangaPage
import app.katari.entry.interactions.manga.page.cache.MangaPageCacheEntryLocks
import app.katari.entry.interactions.manga.page.cache.MangaPageImageStore
import app.katari.entry.interactions.manga.page.cache.MangaPageListStore
import app.katari.entry.interactions.manga.page.cache.MangaPageStagingWrite
import app.katari.entry.interactions.runtime.EntryPageImageCache
import com.jakewharton.disklrucache.DiskLruCache
import kotlinx.serialization.json.Json
import logcat.LogPriority
import okhttp3.Response
import okio.BufferedSource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.Chapter
import java.io.File

internal class MangaPageStore(
    private val directories: AppPrivateDirectories,
    json: Json,
) : EntryPageImageCache {
    // Opening reads the journal from disk, and the store is built at startup long before a reader needs it
    private val diskCacheLazy = lazy {
        DiskLruCache.open(
            File(directories.cache.toFile(), "chapter_disk_cache"),
            PARAMETER_APP_VERSION,
            PARAMETER_VALUE_COUNT,
            PARAMETER_CACHE_SIZE,
        )
    }
    private val diskCache by diskCacheLazy
    private val entryLocks = MangaPageCacheEntryLocks()
    private val pageLists by lazy { MangaPageListStore(diskCache, json, entryLocks) }
    private val images by lazy { MangaPageImageStore(diskCache, entryLocks) }

    override val sizeBytes: Long
        get() = diskCache.directory.walk().filter(File::isFile).sumOf(File::length)

    suspend fun getOrPutPageList(
        chapter: Chapter,
        fetch: suspend () -> List<CachedMangaPage>,
    ): List<CachedMangaPage> = pageLists.getOrPut(chapter, fetch)

    fun putPageListToCache(chapter: Chapter, pages: List<CachedMangaPage>) {
        pageLists.put(chapter, pages)
    }

    override fun isImageInCache(imageUrl: String): Boolean = images.getCommitted(imageUrl) != null

    fun getCommittedImage(imageUrl: String): File? = images.getCommitted(imageUrl)

    override fun getImageFile(imageUrl: String): File = images.file(imageUrl)

    suspend fun getOrPutImage(
        imageUrl: String,
        force: Boolean,
        onFetch: () -> Unit = {},
        fetch: suspend () -> Response,
    ): File = images.getOrPut(imageUrl, force, onFetch, fetch)

    /**
     * A chapter music track as a file the player can open, kept beside the page images it plays under so a track
     * heard once plays again without the network or another unpacking for as long as the cache keeps it. [key] names
     * the track among every chapter's, and [open] reads it when it isn't stored.
     */
    suspend fun getOrPutMusic(key: String, open: suspend () -> BufferedSource): File =
        images.getOrPutFrom("music:$key", force = false, onFetch = {}, open = open)

    fun beginImageWrite(imageUrl: String): MangaPageStagingWrite = images.beginWrite(imageUrl)

    override fun clear(): Int {
        var deletedFiles = 0
        diskCache.directory.listFiles()?.forEach { file ->
            if (file.name != "journal" && !file.name.startsWith("journal.")) {
                try {
                    val key = file.name.substringBeforeLast(".")
                    if (diskCache.remove(key)) deletedFiles++
                } catch (e: Exception) {
                    logcat(LogPriority.WARN, e) { "Failed to remove page cache entry" }
                }
            }
        }
        return deletedFiles
    }

    internal fun close() {
        if (diskCacheLazy.isInitialized()) diskCache.close()
    }
}

private const val PARAMETER_APP_VERSION = 1
private const val PARAMETER_VALUE_COUNT = 1
private const val PARAMETER_CACHE_SIZE = 100L * 1024 * 1024
