package app.katari.desktop.application.installation

import app.katari.core.common.platform.LinuxApi
import app.katari.desktop.application.DesktopAppVariant
import app.katari.desktop.application.LauncherContract
import app.katari.desktop.application.thisProcessLaunch
import java.io.File
import java.nio.file.Path

/**
 * Linux: the app runs from an AppImage, from a folder a system package installed, or from the build tool. The launcher
 * of the first two names the program that starts the app again. Only the release updates itself, and only from an
 * AppImage: a package's files are the package manager's to replace.
 */
@LinuxApi
internal class LinuxAppInstallation : AppInstallation {
    private val program: File? = System.getProperty(LauncherContract.PROGRAM_PROPERTY)?.let(::File)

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
        program
            ?.takeIf {
                DesktopAppVariant.current == DesktopAppVariant.RELEASE &&
                    isAppImage &&
                    System.getProperty("os.arch") in setOf("amd64", "x86_64")
            }
            ?.let(::AppImageUpdate)
    }

    private class AppImageUpdate(private val appImage: File) : InstallationUpdate {
        override fun isPackageName(assetName: String): Boolean = RELEASE_APPIMAGE.matches(assetName)

        override fun checkReplaceable() = AppImageFiles.checkReplaceable(appImage)

        override fun isPackage(file: File): Boolean = AppImageFiles.isAppImage(file)

        override fun replace(file: File) = AppImageFiles.replace(appImage, file)
    }

    private companion object {
        /** The release's AppImage as the release workflow publishes it, `Katari-<version>-x86_64.AppImage`. */
        val RELEASE_APPIMAGE = Regex("""Katari-\d[^/]*-x86_64\.AppImage""")
    }
}
