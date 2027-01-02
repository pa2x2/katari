package app.katari.desktop.application.classdata

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.createFile
import kotlin.io.path.deleteIfExists
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.getLastModifiedTime
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

/**
 * The class data the app keeps for one build of itself, in the folder the AppImage's launcher names after that build
 * and lays out as `AssembleAppDirTask` describes: the JVM records the classes of each run in [sessions], named after
 * its process, and maps [archive] once there is one. What the runs recorded is collected in [collected], and the
 * archive is built from [archived], the collection as it stood then. A new build's collection starts with the previous
 * build's ([takeOverPreviousBuild]).
 *
 * The JVM can't build an archive from any number of lambdas: it keeps the method types a build makes in one table, and
 * fails once that outgrows the largest object an archive can hold. How many types a lambda makes the list doesn't tell,
 * nor does the JVM but in the wording of its log. So once a build fails the archive is built from fewer resolved
 * entries ([reduce]), and where that works the collection is full ([keepBuiltReduced]): it still takes the classes of
 * later runs, but no more entries resolved for them. Leaving out those of screens no longer opened wouldn't do, as a
 * run that maps the archive records all it holds again. A new build starts with the full collection and may add to it
 * until it fails in turn, as its JVM may hold more.
 */
internal class ClassDataFolder(private val folder: Path) {
    val archive: Path = folder.resolve("archive.jsa")

    /** Where a build writes the archive, which takes the place of [archive] once it is whole. */
    val building: Path = folder.resolve("building.jsa")

    val collected: Path = folder.resolve("collected.classlist")

    /** What an archive is built from once one of [collected] failed. */
    val reduced: Path = folder.resolve("reduced.classlist")

    /** What the JVM reports of a build that fails. */
    val buildErrors: Path = folder.resolve("build-errors.txt")

    private val archived = folder.resolve("archive.classlist")
    private val sessions = folder.resolve("sessions")
    private val full = folder.resolve("collected.full")

    /**
     * Starts this build's collection with what the build that ran last before it recorded, so an update keeps the
     * classes of the screens its user opens. Does nothing once this build has a collection. [isPresent] tells whether
     * this build has a class.
     */
    fun takeOverPreviousBuild(isPresent: (className: String) -> Boolean) {
        if (collected.exists()) return
        val previous = otherBuilds()
            .map(::ClassDataFolder)
            .filter { it.sessions.exists() }
            .maxByOrNull { it.sessions.getLastModifiedTime() }
            ?: return
        val recorded = previous.collectionWith(previous.records())
        replace(collected) { recorded.forBuildWith(isPresent).write(it) }
    }

    /** Deletes the class data of the app's other builds, which their launchers alone pass the JVM. */
    @OptIn(kotlin.io.path.ExperimentalPathApi::class)
    fun dropOtherBuilds() {
        otherBuilds().forEach { it.deleteRecursively() }
    }

    private fun otherBuilds() = folder.parent.listDirectoryEntries().filter { it.name != folder.name }

    /** Deletes what a build cut short by the app's end had written. */
    fun dropUnfinishedBuild() {
        listOf(building, reduced, buildErrors).forEach { it.deleteIfExists() }
    }

    fun dropArchive() {
        archive.deleteIfExists()
        archived.deleteIfExists()
    }

    /**
     * Adds what every run recorded to [collected] and returns the whole collection. A run that has ended has its
     * record deleted once it is added; one still running, this one among them, is added as it stands, and whole once
     * it has ended.
     */
    fun collectSessions(isRunning: (processId: Long) -> Boolean): ClassList {
        val records = records()
        val ended = records.filter { record ->
            val processId = record.name.removePrefix(PROCESS_PREFIX).removeSuffix(CLASS_LIST).toLongOrNull()
            processId == null || !isRunning(processId)
        }
        val collection = collectionWith(records)
        replace(collected) { collection.write(it) }
        ended.forEach { it.deleteIfExists() }
        return collection
    }

    /**
     * Whether the archive is worth building from [collection]: there is none, or the runs since it was built recorded
     * enough it lacks to repay a build, which keeps a core busy for several seconds. That is classes it doesn't hold,
     * and classes whose resolved entries came after it, as those of the run it was built during come only as that run
     * ends: without them it holds none of their lambdas, which each run then makes again.
     */
    fun needsBuild(collection: ClassList): Boolean {
        if (!archive.exists()) return true
        val archived = read(archived)
        val lacking = collection.classCount - archived.classCount +
            collection.resolvedClassCount - archived.resolvedClassCount
        return lacking >= CLASSES_WORTH_A_BUILD
    }

    /**
     * Puts the archive just built in [building] in place, as built from [collection]. An app ended in between leaves
     * the archive counted as built from less than it was, which costs at most a build sooner.
     */
    fun keepBuilt(collection: ClassList) {
        Files.move(building, archive, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        replace(archived) { collection.write(it) }
    }

    /**
     * Writes to [reduced] what to build the archive from once a build from [collection] failed, and returns it: all of
     * its classes, with the resolved entries the last archive was built from, or half of its own where that is more, as
     * when there is no archive yet or it was built before its first run had ended. Null where an archive was built from
     * as many already, so that they can't be why the build failed.
     */
    fun reduce(collection: ClassList): ClassList? {
        val archived = if (archive.exists()) read(archived) else ClassList.EMPTY
        if (collection.hasResolvedOf(archived)) return null
        val half = collection.withHalfOfResolved()
        val reduced = if (archived.resolvedClassCount >= half.resolvedClassCount) {
            collection.withResolvedOf(archived)
        } else {
            half
        }
        replace(this.reduced) { reduced.write(it) }
        return reduced
    }

    /** Keeps the archive built from [reduced], and the collection at it. */
    fun keepBuiltReduced(reduced: ClassList) {
        keepBuilt(reduced)
        Files.move(this.reduced, collected, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        if (!full.exists()) full.createFile()
    }

    private fun collectionWith(records: List<Path>): ClassList {
        val isFull = full.exists()
        return records.fold(read(collected)) { collection, file ->
            val record = ClassList.read(file)
            collection + if (isFull) record.withoutResolved() else record
        }
    }

    private fun records() = sessions.listDirectoryEntries("*$CLASS_LIST")

    private fun read(list: Path): ClassList = if (list.exists()) ClassList.read(list) else ClassList.EMPTY

    // Written beside it first, so an app ended midway leaves the file as it was
    private fun replace(file: Path, write: (Path) -> Unit) {
        val partial = file.resolveSibling("${file.name}.partial")
        write(partial)
        Files.move(partial, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    private companion object {
        // The JVM names each run's record after its process, from the launcher's `%p`
        const val PROCESS_PREFIX = "pid"
        const val CLASS_LIST = ".classlist"

        const val CLASSES_WORTH_A_BUILD = 300
    }
}
