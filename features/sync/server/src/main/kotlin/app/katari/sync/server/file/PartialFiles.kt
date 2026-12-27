package app.katari.sync.server.file

import app.katari.sync.server.storage.StorageThreads
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.FileTime
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.fileSize
import kotlin.io.path.getLastModifiedTime
import kotlin.io.path.inputStream
import kotlin.io.path.outputStream
import kotlin.io.path.setLastModifiedTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Files arriving in parts. What has come of one is a file in the data directory whose length says how far it got, so
 * the device sending it, another one sending the same file, and a server started again all carry on from there. One no
 * part has come of for [ABANDONED_AFTER] is removed.
 */
class PartialFiles(private val content: FileContentStore, private val clock: Clock) {
    // Shared by files whose names fall together, which at worst wait for each other's part to be written
    private val locks = List(LOCKS) { Mutex() }

    // Each file's hash as far as its parts were read, since reading a large file again once its last part came would
    // keep the device waiting past its time limit
    private val hashes = ConcurrentHashMap<Path, RunningHash>()

    /**
     * Runs [action], which may block, as the only one working with what has come of the file at [path], where the
     * [FileContentStore] has it.
     */
    suspend fun <T> withFile(path: Path, action: (PartialFile) -> T): T =
        lockOf(path).withLock { withContext(StorageThreads) { action(PartialFile(path)) } }

    fun forgetAbandoned() {
        val before = clock.now().minus(ABANDONED_AFTER).toEpochMilliseconds()
        content.partialPaths().forEach { path ->
            val lock = lockOf(path)
            // Held while a part of it, or of a file sharing its lock, is written; the next sweep looks again
            if (!lock.tryLock()) return@forEach
            try {
                if (path.exists() && path.getLastModifiedTime().toMillis() < before) PartialFile(path).forget()
            } finally {
                lock.unlock()
            }
        }
    }

    private fun lockOf(path: Path): Mutex = locks[path.hashCode().mod(LOCKS)]

    /** What has come of one file; only for the caller [withFile] gave it to. */
    inner class PartialFile internal constructor(val path: Path) {
        val length: Long get() = if (path.exists()) path.fileSize() else 0

        /**
         * Adds [part], a file this may take away, if it starts at [offset] where the file has got to. The [size] of
         * the whole tells an empty file from an empty part, which only asks how far it got.
         */
        fun take(part: Path, offset: Long, size: Long) {
            if (offset == length && (part.fileSize() > 0 || size == 0L)) append(part)
        }

        private fun append(part: Path) {
            if (path.exists()) {
                path.outputStream(StandardOpenOption.APPEND).use { out -> part.inputStream().use { it.copyTo(out) } }
            } else {
                path.parent.createDirectories()
                Files.move(part, path)
            }
            path.setLastModifiedTime(FileTime.fromMillis(clock.now().toEpochMilliseconds()))
            hash().readOn(path)
        }

        /** Of everything that has come; [forget] this file afterwards. */
        fun sha256(): String = hash().also { it.readOn(path) }.finish()

        /** Removes what is left of it here. */
        fun forget() {
            hashes.remove(path)
            path.deleteIfExists()
        }

        private fun hash(): RunningHash = hashes.getOrPut(path, ::RunningHash)
    }

    private class RunningHash {
        private val digest = MessageDigest.getInstance("SHA-256")
        private var position = 0L

        /** Reads what [path] holds past what was read before: everything, after a restart. */
        fun readOn(path: Path) {
            // Its account was wiped meanwhile, and the file starts over
            if (path.fileSize() < position) {
                digest.reset()
                position = 0
            }
            path.inputStream().use { input ->
                input.skipNBytes(position)
                val buffer = ByteArray(BUFFER_BYTES)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                    position += read
                }
            }
        }

        fun finish(): String = digest.digest().toHexString()
    }

    companion object {
        val ABANDONED_AFTER = 7.days

        private const val LOCKS = 64
        private const val BUFFER_BYTES = 256 * 1024
    }
}
