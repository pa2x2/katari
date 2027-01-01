package app.katari.desktop.application.installation

import app.katari.core.common.platform.DesktopOperatingSystem
import app.katari.core.common.platform.LinuxApi
import java.io.File
import java.nio.file.Path

/** How this copy of the app is installed on the system: what starts it again, and whether and how it is updated. */
interface AppInstallation {
    /** The command that starts the app, without arguments; null where the system doesn't tell this process's. */
    fun launch(): List<String>?

    /**
     * The command that starts a process helping this run, without arguments, which works even once an update has
     * replaced the app's files; null where the system doesn't tell this process's. It may start the updated version,
     * so what a helper and the app tell each other has to stay readable to both.
     */
    fun helperLaunch(): List<String>?

    /**
     * How a release reaches the installation; null where the app isn't the one to tell of it, as a development build, a
     * build tool's run or a package someone else makes and updates.
     */
    val update: InstallationUpdate?

    /**
     * The program the desktop can start the app with at the user's login, which outlasts this run; null where the app
     * runs from nothing that does, as a build tool's run, whose build changes under it.
     */
    val loginProgram: Path?
}

/** How a release reaches the installation: the app installs it, or the user does. */
sealed interface InstallationUpdate {
    /** Whether [assetName] is, among a release's files, the package this installation installs. */
    fun isPackageName(assetName: String): Boolean
}

/** The user installs the release's package with the system's package manager, which may do so while the app runs. */
interface SystemPackageUpdate : InstallationUpdate {
    /** The app version the package manager last installed; null while it is replacing it. Reads a file. */
    fun installedVersion(): String?
}

/** The app puts the release's package in its own place, which runs once the app starts again. */
interface SelfUpdate : InstallationUpdate {
    /**
     * Throws [app.katari.appupdate.AppUpdateException] where the installed app can't be replaced, checked before the
     * package, which is large, downloads.
     */
    fun checkReplaceable()

    /** Whether the downloaded [file] is a package this installation can be replaced with. */
    fun isPackage(file: File): Boolean

    /**
     * Puts [file] in the installed app's place. Throws [app.katari.appupdate.AppUpdateException] where it can't.
     */
    fun replace(file: File)
}

@OptIn(LinuxApi::class)
fun systemAppInstallation(operatingSystem: DesktopOperatingSystem): AppInstallation = when (operatingSystem) {
    DesktopOperatingSystem.LINUX -> LinuxAppInstallation()
}
