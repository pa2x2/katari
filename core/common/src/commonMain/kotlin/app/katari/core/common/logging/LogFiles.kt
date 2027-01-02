package app.katari.core.common.logging

import okio.FileSystem
import okio.Path
import okio.SYSTEM

/**
 * The app's log on disk, in [directory]: [current], which [FileLogger] appends to, and [previous], which the current one
 * becomes once it is full. Every run appends, so the log of a crashed run is still there when the crash screen's run
 * dumps it.
 */
open class LogFiles(directory: Path) {
    private val directory: Path by lazy { directory.also(FileSystem.SYSTEM::createDirectories) }

    val current: Path
        get() = directory / "katari.log"

    val previous: Path
        get() = directory / "katari.previous.log"

    /** The files that exist, oldest first. */
    fun existing(): List<Path> = listOf(previous, current).filter(FileSystem.SYSTEM::exists)
}
