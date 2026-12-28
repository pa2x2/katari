package app.katari.telemetry.freeze

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import androidx.core.content.getSystemService
import java.time.Instant

/**
 * When a process started, and the service or receiver Android started it for. Android's record of how a process ended
 * says neither, but keeps a note the process left with it, so [note] leaves one for [of] to read on a later start. A
 * process has a single note, which PostHog claims as well once its captureLowMemoryKills is on.
 *
 * [component] is null where Android started the app for something else, such as a screen, where the note was left after
 * the start, as when someone turns crash reports on, and from Android 17, whose main thread no longer lists what waits
 * for it. There the record of an app that stopped responding names what Android waited for.
 */
internal class ProcessStart private constructor(val at: Instant, val component: String?) {
    companion object {
        /** Call it while the app starts: once the main thread is free, it no longer has what it was started for. */
        fun note(application: Application) {
            val age = SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()
            val note = listOfNotNull(System.currentTimeMillis() - age, componentToStart()).joinToString(SEPARATOR)
            application.getSystemService<ActivityManager>()
                ?.setProcessStateSummary(note.take(MAX_NOTE_BYTES).toByteArray(Charsets.US_ASCII))
        }

        /** What the process that ended with [record] noted; null where it ended before it could. */
        fun of(record: ApplicationExitInfo): ProcessStart? {
            val note = record.processStateSummary?.toString(Charsets.US_ASCII) ?: return null
            val at = note.substringBefore(SEPARATOR).toLongOrNull() ?: return null
            return ProcessStart(Instant.ofEpochMilli(at), note.substringAfter(SEPARATOR, "").ifEmpty { null })
        }

        /**
         * Android asks for a service or receiver through the main thread's queue, where the request waits until
         * Application.onCreate returns, and the queue's description names it. The component itself can't tell: a start
         * that takes too long ends before it is created.
         */
        private fun componentToStart(): String? {
            var component: String? = null
            Looper.getMainLooper().dump(
                { line -> component = component ?: COMPONENT_REQUEST.find(line)?.run { groupValues[1] } },
                "",
            )
            return component?.substringAfter('/')
        }
    }
}

// ActivityThread's CreateServiceData and ReceiverData as they describe themselves, alike from Android 12 to 16
private val COMPONENT_REQUEST = Regex("""(?:CreateServiceData\{.*? className=|ReceiverData\{.*? cmp=)([^\s}]+)""")

private const val SEPARATOR = " "

// More makes ActivityManager.setProcessStateSummary throw
private const val MAX_NOTE_BYTES = 128
