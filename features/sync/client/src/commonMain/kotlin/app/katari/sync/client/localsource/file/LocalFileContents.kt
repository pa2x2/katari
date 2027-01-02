package app.katari.sync.client.localsource.file

import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.localtitle.chapter.PictureFolder
import app.katari.sync.client.file.local.ContentDigest
import app.katari.sync.client.file.local.READ_BYTES
import app.katari.sync.client.server.UploadSource
import app.katari.sync.client.server.asUploadSource
import app.katari.sync.records.payload.SyncedFile
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import tachiyomi.core.common.storage.openInputStream
import tachiyomi.source.local.title.LocalTitleFile
import java.io.File
import java.io.OutputStream

/** Reads the files of local titles as they travel: a folder of pictures as one pack ([PictureFolder]). */
@Inject
class LocalFileContents(directories: AppPrivateDirectories) {
    /** Where the packs of folders of pictures are kept while they travel. */
    internal val packs = File(directories.cache.toFile(), "sync-local-titles")

    /** What [file] holds; null when it changed while it was read. */
    suspend fun contentOf(file: LocalTitleFile): SyncedFile? = withContext(Dispatchers.IO) {
        val digest = ContentDigest()
        if (file.isPictureFolder) {
            pack(file, digest)
            val now = LocalTitleFile.of(file.file, file.path, isPictureFolder = true)
            digest.content().takeIf { now.size == file.size && now.modifiedAt == file.modifiedAt }
        } else {
            file.file.openInputStream().use { input ->
                val buffer = ByteArray(READ_BYTES)
                while (true) {
                    ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.write(buffer, 0, read)
                }
            }
            digest.content().takeIf { it.size == file.size }
        }
    }

    /** Gives [use] the bytes of [file] to upload, for as long as it runs. */
    suspend fun <T> read(file: LocalTitleFile, use: suspend (UploadSource) -> T): T {
        if (!file.isPictureFolder) {
            return use(
                object : UploadSource {
                    override fun length() = file.file.length()

                    override fun open() = file.file.openInputStream()
                },
            )
        }
        val pack = withContext(Dispatchers.IO) {
            packs.mkdirs()
            File.createTempFile("chapter", ".zip", packs)
        }
        try {
            withContext(Dispatchers.IO) { pack.outputStream().buffered().use { pack(file, it) } }
            return use(pack.asUploadSource())
        } finally {
            pack.delete()
        }
    }

    private fun pack(folder: LocalTitleFile, output: OutputStream) {
        val files = folder.file.listWithDetails().filterNot { it.isDirectory }.mapNotNull { listed ->
            listed.name?.let { PictureFolder.PackedFile(it, listed.file::openInputStream) }
        }
        PictureFolder.pack(files, output)
    }
}
