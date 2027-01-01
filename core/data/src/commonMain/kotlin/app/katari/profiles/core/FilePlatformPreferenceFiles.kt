package app.katari.profiles.core

import app.katari.core.platform.storage.AppPrivateDirectories
import dev.zacsweers.metro.Inject
import tachiyomi.core.common.preference.FilePreferenceStore
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.PlatformPreferenceFile
import tachiyomi.core.common.preference.PlatformPreferenceFiles
import tachiyomi.core.common.preference.PreferenceStore

/** Each store in a file of its own beside the app's other data. */
@Inject
class FilePlatformPreferenceFiles(
    private val directories: AppPrivateDirectories,
    private val profileStore: ProfileStore,
) : PlatformPreferenceFiles {
    override fun open(file: PlatformPreferenceFile): PreferenceStore = when (file) {
        // The profile store's own instance, as two stores of one file would overwrite each other's writes
        PlatformPreferenceFile.DEFAULT -> profileStore.basePreferenceStore()
        PlatformPreferenceFile.LEGACY_TRACKING_QUEUE -> store("tracking-queue.json")
        PlatformPreferenceFile.MANGA_DOWNLOAD_QUEUE -> store("manga-download-queue.json")
        PlatformPreferenceFile.MANGA_CHAPTERS_TO_DELETE -> store("manga-chapters-to-delete.json")
        PlatformPreferenceFile.ANIME_DOWNLOAD_QUEUE -> store("anime-download-queue.json")
        // Only Android's versions kept either in a file of its own
        PlatformPreferenceFile.LEGACY_BOOK_DOWNLOAD_QUEUE,
        PlatformPreferenceFile.LEGACY_DOWNLOAD_EXECUTION,
        -> InMemoryPreferenceStore()
    }

    private fun store(name: String): PreferenceStore = FilePreferenceStore((directories.files / name).toNioPath())
}
