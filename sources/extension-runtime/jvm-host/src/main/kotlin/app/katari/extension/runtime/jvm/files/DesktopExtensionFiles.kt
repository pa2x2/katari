package app.katari.extension.runtime.jvm.files

import eu.kanade.tachiyomi.extension.platform.ExtensionFiles
import okio.Path
import java.nio.file.Files

/**
 * The extension folders at the paths the desktop composition picks in the app's data and cache folders, each made when
 * it's asked for, as Android's app folders always exist: the cache one may have been cleared while the app ran.
 */
class DesktopExtensionFiles(
    fileExtensionRoot: Path,
    privateApkDir: Path,
    downloadDir: Path,
) : ExtensionFiles {

    override val fileExtensionRoot: Path = fileExtensionRoot
        get() = field.also { Files.createDirectories(it.toNioPath()) }

    override val privateApkDir: Path = privateApkDir
        get() = field.also { Files.createDirectories(it.toNioPath()) }

    override val downloadDir: Path = downloadDir
        get() = field.also { Files.createDirectories(it.toNioPath()) }
}
