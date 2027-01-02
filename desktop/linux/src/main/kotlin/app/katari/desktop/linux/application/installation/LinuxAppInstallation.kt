package app.katari.desktop.linux.application.installation

import app.katari.desktop.application.DesktopAppVariant
import app.katari.desktop.application.LauncherContract
import app.katari.desktop.application.installation.AppInstallation
import app.katari.desktop.application.installation.InstallationUpdate
import app.katari.desktop.application.installation.SelfUpdate
import app.katari.desktop.application.installation.SystemPackageUpdate
import app.katari.desktop.application.thisProcessLaunch
import app.katari.desktop.linux.application.LinuxLauncherContract
import java.io.File
import java.io.IOException
import java.nio.file.Path

/**
 * Linux: the app runs from an AppImage, from a folder a system package installed, or from the build tool. The launcher
 * of the first two names the program that starts the app again. Only the release is updated: an AppImage by itself, and
 * Katari's own Debian package by the user, whom the app tells of a new one. Other packages are their makers' to update.
 */
internal class LinuxAppInstallation : AppInstallation {
    private val program: File? = System.getProperty(LauncherContract.PROGRAM_PROPERTY)?.let(::File)

    /** Where the app runs from a folder, what Katari's own Debian package puts beside the launcher in it. */
    private val debVersionFile: File? by lazy {
        program?.takeIf { !isAppImage }?.canonicalFile?.resolveSibling(LinuxLauncherContract.DEB_VERSION_FILE_NAME)
    }

    private val isAppImage: Boolean by lazy { program != null && AppImageFiles.isAppImage(program) }

    /**
     * The program, where a launcher named one. The Java command that runs the app won't do: an AppImage's files are
     * mounted only while its first process lives, which ends as this one does, and a package's upgrade takes away the
     * jars the command names.
     */
    override fun launch(): List<String>? = program?.let { listOf(it.path) } ?: thisProcessLaunch()

    /** An AppImage's files stay mounted as they are while the app runs, and mounting it once more takes longer. */
    override fun helperLaunch(): List<String>? = if (isAppImage) thisProcessLaunch() else launch()

    /** An update replaces the program in its place; moving it leaves a login start behind until it runs again. */
    override val loginProgram: Path? = program?.toPath()

    override val update: InstallationUpdate? by lazy {
        when {
            program == null || DesktopAppVariant.current != DesktopAppVariant.RELEASE -> null
            System.getProperty("os.arch") !in setOf("amd64", "x86_64") -> null
            isAppImage -> AppImageUpdate(program)
            else -> debVersionFile?.takeIf(File::isFile)?.let(::DebUpdate)
        }
    }

    private class DebUpdate(private val versionFile: File) : SystemPackageUpdate {
        override fun isPackageName(assetName: String): Boolean = RELEASE_DEB.matches(assetName)

        override fun installedVersion(): String? = try {
            versionFile.readText()
        } catch (_: IOException) {
            null
        }
    }

    private class AppImageUpdate(private val appImage: File) : SelfUpdate {
        override fun isPackageName(assetName: String): Boolean = RELEASE_APPIMAGE.matches(assetName)

        override fun checkReplaceable() = AppImageFiles.checkReplaceable(appImage)

        override fun isPackage(file: File): Boolean = AppImageFiles.isAppImage(file)

        override fun replace(file: File) = AppImageFiles.replace(appImage, file)
    }

    private companion object {
        /** The release's AppImage as the release workflow publishes it, `Katari-<version>-x86_64.AppImage`. */
        val RELEASE_APPIMAGE = Regex("""Katari-\d[^/]*-x86_64\.AppImage""")

        /** The release's Debian package, `Katari-<version>-amd64.deb`. */
        val RELEASE_DEB = Regex("""Katari-\d[^/]*-amd64\.deb""")
    }
}
