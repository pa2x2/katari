package app.katari.extension.runtime.jvm.install

import app.katari.extension.runtime.jvm.apk.DesktopExtensionPackage
import app.katari.extension.runtime.jvm.apk.DesktopExtensionPackages
import app.katari.extension.runtime.jvm.conversion.ConvertedJarCache
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.extension.platform.ExtensionFiles
import eu.kanade.tachiyomi.extension.platform.ExtensionInstallEvents
import eu.kanade.tachiyomi.extension.platform.ExtensionPackage
import eu.kanade.tachiyomi.extension.platform.ExtensionPackageInstaller
import eu.kanade.tachiyomi.extension.util.ExtensionInstaller.InstallRoute
import eu.kanade.tachiyomi.extension.util.ExtensionInstaller.UserActionBehavior
import eu.kanade.tachiyomi.extension.util.ExtensionLoader
import logcat.LogPriority
import okio.Path
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Installs apks the only way desktop has: as the app's private copy, with the checks Android's private install makes
 * (no downgrade, and an update signed with the installed version's key). The apk's code is converted before the copy
 * replaces anything ([InstallStep.Converting]), so an apk the host can't convert leaves the installed version as it
 * was. Uninstalling deletes the copy and its converted jars.
 */
class DesktopExtensionPackageInstaller(
    private val loader: Lazy<ExtensionLoader>,
    private val files: ExtensionFiles,
    private val installEvents: ExtensionInstallEvents,
    private val jars: ConvertedJarCache,
) : ExtensionPackageInstaller {

    override fun install(
        downloadId: Long,
        apk: Path,
        extensionPackage: ExtensionPackage,
        userActionBehavior: UserActionBehavior,
        route: InstallRoute,
        onStep: (InstallStep) -> Unit,
    ) {
        val file = apk.toFile()
        try {
            installPrivately(file, extensionPackage as DesktopExtensionPackage, onStep)
            onStep(InstallStep.Installed)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to install extension privately" }
            onStep(InstallStep.Error.from(e))
        } finally {
            file.delete()
        }
    }

    private fun installPrivately(file: File, extension: DesktopExtensionPackage, onStep: (InstallStep) -> Unit) {
        val currentExtension = loader.value.checkPrivateReplacement(extension)

        onStep(InstallStep.Converting)
        val _ = jars.jarOf(extension)

        val target = DesktopExtensionPackages.privateApk(files, extension.packageName)
        val staged = File(target.parentFile, "${target.name}.part")
        try {
            target.parentFile.mkdirs()
            file.copyTo(staged, overwrite = true)
            // A rename in one folder, which replaces the installed copy at once
            Files.move(staged.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (e: IOException) {
            throw IOException("Unable to replace ${target.name}", e)
        } finally {
            staged.delete()
        }
        if (currentExtension != null) {
            installEvents.announceReplaced(extension.packageName)
        } else {
            installEvents.announceAdded(extension.packageName)
        }
    }

    // Each install finishes inside install(), so none waits in a queue
    override fun cancel(downloadId: Long) = Unit

    // No install here waits on a system prompt
    override fun showPrompt(downloadId: Long) = Unit

    override fun isInstalledShared(packageName: String): Boolean = false

    override fun uninstallShared(packageName: String) = error("Desktop installs no extension for every app")

    override fun deletePrivate(packageName: String) {
        DesktopExtensionPackages.privateApk(files, packageName).delete()
        jars.remove(packageName)
    }
}
