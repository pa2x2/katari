package app.katari.gradle.desktoppackage

import app.katari.gradle.desktop.DesktopTarget
import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.file.FileCollection
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.TaskProvider

/** How the desktop app is packed for one [target]: into the packages its system's users install. */
internal interface DesktopPackaging {
    val target: DesktopTarget

    /** The names of the tasks that make the packages. */
    val packageTasks: List<String>

    /** Registers [packageTasks], which pack [app], in [project]. */
    fun register(project: Project, app: PackagedApp)
}

/** What a package is made from, the same for every system. */
internal class PackagedApp(
    val identity: DesktopPackageIdentity,
    /** In class path order. */
    val jars: FileCollection,
    /** What a package calls each of [jars], in the same order, as jars of different modules share file names. */
    val jarNames: Provider<List<String>>,
    /** What a package leaves out of its jars, by their [jarNames]. */
    val unusedFiles: Provider<Map<String, UnusedLibraryFiles>>,
    val runtime: Provider<Directory>,
    val mainClass: Provider<String>,
    val jvmArguments: Provider<List<String>>,
    val icon: Provider<RegularFile>,
    val splash: Provider<RegularFile>,
    /** Passes once the app can run on [runtime]; every package's tasks depend on it. */
    val check: TaskProvider<*>,
)

/** What the packages of the release and of the development build are called. */
internal enum class DesktopPackageIdentity(
    val applicationId: String,
    val displayName: String,
    /** How the packages' file names start. */
    val fileName: String,
    /** The name of the app's own folder in each of the system's folders for apps, as `DesktopAppVariant` names it. */
    val directoryName: String,
    /** The links the app opens, such as `katari`; none for a build that leaves links to another. */
    val linkSchemes: List<String>,
) {
    RELEASE(
        applicationId = "app.katari.desktop",
        displayName = "Katari",
        fileName = "Katari",
        directoryName = "katari",
        linkSchemes = listOf("katari", "tachiyomi", "app.katari", "katari-sync"),
    ),
    DEVELOPMENT(
        applicationId = "app.katari.desktop.dev",
        displayName = "Katari Dev",
        fileName = "Katari-Dev",
        directoryName = "katari-dev",
        linkSchemes = emptyList(),
    ),
}
