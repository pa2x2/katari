package app.katari.core.common.logging

import logcat.LogPriority
import logcat.LogcatLogger
import okio.BufferedSink
import okio.FileSystem
import okio.IOException
import okio.SYSTEM
import okio.buffer
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

/**
 * Appends the app's log to [files], for a system that keeps no log of its apps' own, so that there are logs to dump.
 * Each line carries the time and [processId], as two processes write to the file around a crash. Every line is written
 * through at once, since a crash may end the process before a buffer would. Priorities below [minPriority] are dropped.
 */
class FileLogger(
    private val files: LogFiles,
    private val minPriority: LogPriority,
    private val processId: Long,
) : LogcatLogger {
    private var sink: BufferedSink? = null
    private var written = 0L

    override fun isLoggable(priority: LogPriority, tag: String): Boolean =
        priority.priorityInt >= minPriority.priorityInt

    @Synchronized
    override fun log(priority: LogPriority, tag: String, message: String) {
        val line = "${OffsetDateTime.now().format(TIME_FORMAT)} $processId ${priority.name.first()}/$tag: $message\n"
        try {
            val out = sink ?: open()
            out.writeUtf8(line).flush()
            written += line.length
            if (written > MAX_FILE_SIZE) {
                out.close()
                sink = null
            }
        } catch (e: IOException) {
            // The log has nowhere else to report this to
            System.err.println("Can't write the log file: $e")
            sink = null
        }
    }

    private fun open(): BufferedSink {
        if (currentSize() > MAX_FILE_SIZE) FileSystem.SYSTEM.atomicMove(files.current, files.previous)
        written = currentSize()
        return FileSystem.SYSTEM.appendingSink(files.current).buffer().also { sink = it }
    }

    private fun currentSize(): Long = FileSystem.SYSTEM.metadataOrNull(files.current)?.size ?: 0L

    private companion object {
        // The log keeps at most two files of this size, the current one and the one before
        const val MAX_FILE_SIZE = 2L * 1024 * 1024
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS xx")
    }
}
