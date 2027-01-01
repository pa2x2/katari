package tachiyomi.source.local.title

import app.katari.core.image.decode.isImageFile
import app.katari.localtitle.details.TitlePicture
import app.katari.localtitle.file.isPictureFile
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.openInputStream
import tachiyomi.source.local.server.ServerTitle
import tachiyomi.source.local.server.ServerTitleFile

/** A title: its [directory] here, null where there is none, and what the server has of it, null where that is nothing. */
internal class LocalTitle(val directory: StorageFile?, val server: ServerTitle?) {
    /** The title's folder as it would be with everything here. */
    val folder = PlacedTitleFile(directory?.let(StoredTitleFile::of), server?.folder)

    /** Whether neither has it now, as when its folder is on a card that was taken out. */
    val isNowhere: Boolean get() = directory == null && server == null

    /** What is straight in the folder here. */
    val filesHere: List<StorageFile> by lazy { directory?.listFiles().orEmpty() }

    /** What the server has at [file]'s place, null where it has nothing. */
    fun onServer(file: PlacedTitleFile): ServerTitleFile? = file.serverPath?.let { server?.get(it) }

    /** Where an image loader finds the picture [file]. */
    fun address(file: PlacedTitleFile): String? = file.stored?.file?.uri ?: onServer(file)?.address

    /** The one straight in the folder that is named for [picture]. */
    fun pictureNamedFor(picture: TitlePicture): PlacedTitleFile? {
        val onServer = server?.folder?.files().orEmpty().filter { picture.isNamedBy(it.name) }
        // The name first: Android's storage is asked again for whether each is a file
        val here = filesHere.asSequence()
            .filter { picture.isNamedBy(it.name.orEmpty()) }
            .map { file -> PlacedTitleFile(StoredTitleFile.of(file), onServer.find { it.name == file.name }) }
        val there = onServer.asSequence().map { PlacedTitleFile(here = null, it) }
        return (here + there).firstOrNull(PlacedTitleFile::isPicture)
    }

    /** Whether [file] was downloaded to this device and not changed here since, which makes the server's the original. */
    fun isDownload(file: PlacedTitleFile): Boolean {
        val download = onServer(file)?.download ?: return false
        val here = file.stored ?: return false
        // What is known of a folder is of its pictures together, which would all have to be looked at
        return here.isFolder || (here.size == download.size && here.modifiedAt == download.modifiedAt)
    }

    /** When [file] changed last, on whichever device it was made. */
    fun modifiedAt(file: PlacedTitleFile): Long {
        val original = onServer(file).takeIf { file.stored == null || isDownload(file) }
        return (original?.modifiedAt ?: file.stored?.modifiedAt ?: 0L).coerceAtLeast(0L)
    }
}

/** Whether it is a picture: of one only the server has, by its name alone. */
internal fun PlacedTitleFile.isPicture(): Boolean {
    val file = stored?.file
        ?: return !isFolder && isPictureFile(name)
    return file.isFile && isImageFile(name) { file.openInputStream() }
}
