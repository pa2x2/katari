package app.katari.entry.interactions.manga.download

import app.katari.entry.interactions.manga.download.model.MangaDownload
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.source.service.awaitInitialized

/**
 * This class is used to persist active downloads across application restarts.
 */
internal class DownloadStore(
    private val backend: MangaDownloadStoreBackend,
    private val sourceManager: SourceManager,
    private val json: Json,
    private val entryRepository: EntryRepository,
    private val entryChapterRepository: EntryChapterRepository,
) {
    constructor(
        preferences: PreferenceStore,
        sourceManager: SourceManager,
        json: Json,
        entryRepository: EntryRepository,
        entryChapterRepository: EntryChapterRepository,
    ) : this(
        backend = PreferenceMangaDownloadStoreBackend(preferences),
        sourceManager = sourceManager,
        json = json,
        entryRepository = entryRepository,
        entryChapterRepository = entryChapterRepository,
    )

    /**
     * Counter used to keep the queue order.
     */
    private var counter = 0

    /**
     * Adds a list of downloads to the store.
     *
     * @param downloads the list of downloads to add.
     */
    fun addAll(downloads: List<MangaDownload>) {
        backend.putAll(downloads.associate { getKey(it) to serialize(it) })
    }

    /**
     * Removes a download from the store.
     *
     * @param download the download to remove.
     */
    fun remove(download: MangaDownload) {
        backend.remove(setOf(getKey(download)))
    }

    /**
     * Removes a list of downloads from the store.
     *
     * @param downloads the download to remove.
     */
    fun removeAll(downloads: List<MangaDownload>) {
        backend.remove(downloads.mapTo(mutableSetOf(), ::getKey))
    }

    /**
     * Removes all the downloads from the store.
     */
    fun clear() {
        backend.clear()
    }

    /**
     * Returns the preference's key for the given download.
     *
     * @param download the download.
     */
    private fun getKey(download: MangaDownload): String {
        return "${download.entry.profileId}:${download.entry.id}:${download.chapter.id}"
    }

    suspend fun restore(): List<MangaDownload> {
        // A download whose source isn't registered yet would be dropped
        sourceManager.awaitInitialized()
        val objs = backend.values()
            .mapNotNull { (_, value) -> value as? String }
            .mapNotNull { deserialize(it) }
            .sortedBy { it.order }

        val entriesByProfile = objs
            .mapNotNull { stored -> stored.profileId?.let { it to stored.mangaId } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (profileId, entryIds) ->
                entryRepository.getEntriesByIds(entryIds, profileId).associateBy(Entry::id)
            }
        val legacyEntries = mutableMapOf<Long, Entry?>()
        val downloads = objs.mapNotNull { stored ->
            val entry = if (stored.profileId != null) {
                entriesByProfile[stored.profileId]?.get(stored.mangaId)
            } else {
                legacyEntries.getOrPut(stored.mangaId) {
                    entryRepository.getEntryById(stored.mangaId)
                }
            }?.takeIf {
                it.type == EntryType.MANGA &&
                    (stored.profileId == null || it.profileId == stored.profileId) &&
                    (stored.sourceId == null || it.source == stored.sourceId)
            } ?: return@mapNotNull null
            val source = sourceManager.get(entry.source) ?: return@mapNotNull null
            val chapter = entryChapterRepository.getChapterById(stored.chapterId)
                ?.takeIf { it.entryId == entry.id }
                ?: return@mapNotNull null
            MangaDownload(source, entry, chapter)
        }

        // Clear the store, downloads will be added again immediately.
        clear()
        return downloads
    }

    /**
     * Converts a download to a string.
     *
     * @param download the download to serialize.
     */
    private fun serialize(download: MangaDownload): String {
        val obj = DownloadObject(
            mangaId = download.entry.id,
            chapterId = download.chapter.id,
            order = counter++,
            profileId = download.entry.profileId,
            sourceId = download.entry.source,
        )
        return json.encodeToString(obj)
    }

    /**
     * Restore a download from a string.
     *
     * @param string the download as string.
     */
    private fun deserialize(string: String): DownloadObject? {
        return try {
            json.decodeFromString<DownloadObject>(string)
        } catch (e: Exception) {
            null
        }
    }
}

internal interface MangaDownloadStoreBackend {
    fun values(): Map<String, *>
    fun putAll(values: Map<String, String>)
    fun remove(keys: Set<String>)
    fun clear()
}

/** Keeps each download under its key in [preferences], which holds nothing else. */
private class PreferenceMangaDownloadStoreBackend(
    private val preferences: PreferenceStore,
) : MangaDownloadStoreBackend {
    override fun values(): Map<String, *> = preferences.getAll()

    override fun putAll(values: Map<String, String>) {
        values.forEach { (key, value) -> preferences.getString(key).set(value) }
    }

    override fun remove(keys: Set<String>) {
        keys.forEach { preferences.getString(it).delete() }
    }

    override fun clear() {
        remove(preferences.getAll().keys)
    }
}

/**
 * Class used for download serialization
 *
 * @param mangaId the id of the manga.
 * @param chapterId the id of the chapter.
 * @param order the order of the download in the queue.
 */
@Serializable
private data class DownloadObject(
    val mangaId: Long,
    val chapterId: Long,
    val order: Int,
    val profileId: Long? = null,
    val sourceId: Long? = null,
)
