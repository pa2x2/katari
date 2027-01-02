package app.katari.desktop.application.classdata

import app.katari.core.metro.AppCoroutineScope
import app.katari.desktop.application.LauncherContract
import app.katari.desktop.system.DesktopSystem
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.IOException
import java.lang.management.ManagementFactory
import kotlin.io.path.Path
import kotlin.io.path.deleteIfExists
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Keeps the archive of the app's classes that the JVM maps as the app starts, in place of loading, verifying and
 * linking them from the jars, which is most of what a start does before the window shows, and much of what a screen's
 * first opening does besides running its code for the first time. The app's launcher has the JVM record the
 * classes of each run and map the archive once there is one ([ClassDataFolder]). A while into a run, once its start
 * has settled, the app collects what its runs recorded and builds the archive from it ([ArchiveBuild]), and builds it
 * again once later runs have recorded enough it lacks, such as the classes of screens the earlier runs never opened. A
 * build the app's end cuts short starts over in a later run. An update has the new version build its first archive
 * before it starts ([FirstArchiveBuild]). Without the launcher nothing records or maps classes, and this does nothing.
 */
@Inject
@SingleIn(AppScope::class)
class ClassDataArchive(
    private val system: DesktopSystem,
    @AppCoroutineScope private val scope: CoroutineScope,
) {
    private val folder = System.getProperty(LauncherContract.CLASS_DATA_PROPERTY)?.let { ClassDataFolder(Path(it)) }
    private var upkeep: Job? = null

    fun start() {
        val folder = folder ?: return
        upkeep = scope.launch(Dispatchers.IO) {
            delay(START_DELAY)
            try {
                keepUp(folder)
            } catch (e: IOException) {
                logcat(LogPriority.WARN, e) { "Can't keep the class data archive" }
            }
        }
    }

    /** Ends the upkeep as the app quits, and with it a build under way. */
    fun stop() {
        upkeep?.cancel()
    }

    /**
     * Has the version an update installed, which [launch] starts, build its archive. This version's upkeep ends first:
     * its own archive has no more runs to serve, and it would delete the new one as another build's.
     */
    suspend fun buildForUpdate(launch: List<String>, onProgress: (Float) -> Unit) {
        upkeep?.cancelAndJoin()
        FirstArchiveBuild.runIn(launch, onProgress)
    }

    private suspend fun keepUp(folder: ClassDataFolder) {
        folder.takeOverPreviousBuild(::isOnClassPath)
        folder.dropOtherBuilds()
        // What a build an earlier run's end cut short had written
        folder.building.deleteIfExists()
        if (startedWithArchive() && !sharesClasses()) {
            logcat(LogPriority.WARN) { "The JVM refused the class data archive; building it again" }
            folder.dropArchive()
        }
        val collection = folder.collectSessions(::isRunning)
        if (!folder.needsBuild(collection)) return
        val started = TimeSource.Monotonic.markNow()
        val built = ArchiveBuild.run(system, folder, collection) ?: return
        if (built) {
            logcat { "Built the class data archive of ${collection.classCount} classes in ${started.elapsedNow()}" }
        } else {
            logcat(LogPriority.WARN) { "The class data archive's build failed" }
        }
    }

    private fun startedWithArchive() =
        ManagementFactory.getRuntimeMXBean().inputArguments.any { it.startsWith(ARCHIVE_OPTION) }

    // The JVM tells it shares classes from an archive in its own description, and only then
    private fun sharesClasses() = SHARING in System.getProperty("java.vm.info").orEmpty()

    private companion object {
        const val ARCHIVE_OPTION = "-XX:SharedArchiveFile="
        const val SHARING = "sharing"

        val START_DELAY = 20.seconds
    }
}

internal fun isRunning(processId: Long): Boolean =
    ProcessHandle.of(processId).map(ProcessHandle::isAlive).orElse(false)

/** Whether this build of the app, or the runtime it brings, has the class [name], as a class list names it. */
internal fun isOnClassPath(name: String): Boolean = ClassLoader.getSystemResource("$name.class") != null
