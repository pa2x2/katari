package app.katari.extension.runtime.jvm.conversion

import app.katari.extension.runtime.jvm.apk.DesktopExtensionPackage
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.createDirectories
import kotlin.io.path.getLastModifiedTime
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.time.measureTime

/**
 * The jars apks were converted to, in [root]: `<package>/<apk SHA-256>-<converter version>.jar`, so a changed apk or a
 * new converter gets a new jar and an unchanged one is converted once. A jar is written in a temporary folder and moved
 * into place, so a conversion cut short leaves nothing that looks finished. The temporary folder is each conversion's
 * own, as the crash screen's process may convert the same apk while the app does: each then moves a whole jar into
 * place. Converting a package's jar removes the package's older ones. The folder is a cache: anything deleted from it
 * is converted again when next needed.
 */
class ConvertedJarCache(private val root: Path) {

    private val locks = ConcurrentHashMap<Path, Any>()

    /** The jar of [extensionPackage], converted first when it has none yet. Throws [DexConversionException]. */
    fun jarOf(extensionPackage: DesktopExtensionPackage): Path {
        val directory = packageDirectory(extensionPackage.packageName)
        val jar = directory.resolve("${extensionPackage.sha256}-${DexConversion.converterVersion}.jar")
        if (jar.isRegularFile()) return jar
        synchronized(locks.computeIfAbsent(jar) { Any() }) {
            if (jar.isRegularFile()) return jar
            directory.createDirectories()
            // The converter's libraries put temporary files of their own beside what they write, so they need a folder
            val conversion = Files.createTempDirectory(directory, "converting-")
            try {
                val converted = conversion.resolve(jar.fileName)
                val took = measureTime { DexConversion.convert(extensionPackage.apk, converted) }
                logcat(LogPriority.INFO) {
                    "Converted ${extensionPackage.packageName} in ${took.inWholeMilliseconds} ms"
                }
                // The temporary folder is inside the jar's, so the move is a rename
                Files.move(converted, jar, StandardCopyOption.ATOMIC_MOVE)
            } finally {
                conversion.toFile().deleteRecursively()
            }
            directory.listDirectoryEntries()
                .filter { it != jar && !it.mayBeConverting() }
                .forEach { it.toFile().deleteRecursively() }
            return jar
        }
    }

    /** Removes every jar of [packageName], once it's uninstalled. */
    fun remove(packageName: String) {
        packageDirectory(packageName).toFile().deleteRecursively()
    }

    /**
     * Whether this is the temporary folder of a conversion another process may still be at. One a killed process left
     * behind can't be told from it but by its age.
     */
    private fun Path.mayBeConverting(): Boolean {
        if (!isDirectory()) return false
        val changedAt = try {
            getLastModifiedTime().toInstant()
        } catch (_: NoSuchFileException) {
            // Its conversion just ended
            return true
        }
        return changedAt > Instant.now() - LONGEST_CONVERSION
    }

    private fun packageDirectory(packageName: String): Path {
        // A package name is a folder name here, so it's held to what Android allows in one
        require(PACKAGE_NAME.matches(packageName)) { "Not a package name: $packageName" }
        return root.resolve(packageName)
    }

    private companion object {
        val LONGEST_CONVERSION: Duration = Duration.ofHours(1)

        val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
    }
}
