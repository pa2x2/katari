package app.katari.sync.server.storage

import com.sun.security.auth.module.UnixSystem
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.listDirectoryEntries

/**
 * Something about the data directory that keeps the server from starting and that the person running it has to fix,
 * said in a way they can act on. The commands print [message] alone, with no stack trace.
 */
class DataDirectoryProblem(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Creates [directory] if needed and makes sure the server can write it and everything at its top. A host folder mounted
 * as the data directory belongs to whoever created it on the host, usually root, while the image runs as an
 * unprivileged user; SQLite would only say it can't open the database.
 */
fun prepareDataDirectory(directory: Path) {
    val unwritable = try {
        directory.createDirectories()
        (listOf(directory) + directory.listDirectoryEntries()).firstOrNull { !Files.isWritable(it) }
    } catch (e: AccessDeniedException) {
        Path.of(e.file)
    }
    if (unwritable != null) {
        val user = UnixSystem()
        val chown = "chown -R ${user.uid}:${user.gid}"
        throw DataDirectoryProblem(
            "The server runs as uid ${user.uid} and can't write $unwritable. Give that user everything in the data " +
                "directory: `$chown` the host folder mounted at $directory, or for a Docker volume, " +
                "`docker run --rm -v <volume>:$directory alpine $chown $directory`.",
        )
    }
}
