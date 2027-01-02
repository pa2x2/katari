package app.katari.webview.jcef.runtime

import com.jetbrains.cef.JCefAppConfig
import com.jetbrains.cef.JCefVersionDetails
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.File
import kotlin.io.path.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.useDirectoryEntries

sealed interface JcefPresence {
    /**
     * [version] names JCEF and its Chromium, as "JCEF 150.0.14 (Chromium 150.0.7871.129)"; [chromiumVersion] is the
     * Chromium's alone, as "150.0.7871.129".
     */
    data class Present(val version: String, val chromiumVersion: String) : JcefPresence

    /** The Java runtime carries no JCEF, as every runtime but the JetBrains Runtime with JCEF. */
    data object Absent : JcefPresence
}

/**
 * Whether the running JVM carries JCEF: the JetBrains Runtime's `jcef` module, and where the runtime keeps its own
 * native files, `sun.boot.library.path`, Chromium's server with Chromium beside it and the library JCEF reads the
 * server's pictures through. It loads nothing and starts nothing, so it can run before the window toolkit is chosen. It
 * names no JCEF class itself, as a runtime without JCEF couldn't load it.
 */
internal object JcefPresenceCheck {
    fun check(): JcefPresence {
        if (ModuleLayer.boot().findModule(JCEF_MODULE).isEmpty) return JcefPresence.Absent
        val libraryPath = System.getProperty(RUNTIME_LIBRARY_PATH).orEmpty().split(File.pathSeparator)
            .map(::Path)
            .filter { it.isDirectory() }
        val missing = NATIVE_FILES.filter { file ->
            libraryPath.none { directory -> directory.useDirectoryEntries(file) { it.any() } }
        }
        if (missing.isNotEmpty()) {
            logcat(LogPriority.WARN) { "The Java runtime has JCEF but not its native files $missing" }
            return JcefPresence.Absent
        }
        return JcefModuleVersion.read() ?: JcefPresence.Absent
    }
}

private const val JCEF_MODULE = "jcef"

private const val RUNTIME_LIBRARY_PATH = "sun.boot.library.path"

// As globs: what the name of a program ends with is the operating system's
private val NATIVE_FILES = listOf(
    "${Chromium.SERVER}{,.exe}",
    System.mapLibraryName("cef"),
    // Shared memory between the app and the server, which carries the pictures of the pages
    System.mapLibraryName("shared_mem_helper"),
)

/** The version JCEF's module records, read only once the module is known to be there. */
private object JcefModuleVersion {
    fun read(): JcefPresence.Present? {
        val details = try {
            JCefAppConfig.getVersionDetails()
        } catch (e: JCefVersionDetails.VersionUnavailableException) {
            logcat(LogPriority.WARN, e) { "The Java runtime's JCEF doesn't tell its version" }
            return null
        }
        val cef = details.cefVersion
        val chromium = details.chromiumVersion
        val chromiumVersion = "${chromium.major}.${chromium.minor}.${chromium.build}.${chromium.patch}"
        return JcefPresence.Present(
            version = "JCEF ${cef.major}.${cef.api}.${cef.patch} (Chromium $chromiumVersion)",
            chromiumVersion = chromiumVersion,
        )
    }
}
