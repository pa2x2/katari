package app.katari.gradle.deb

import app.katari.gradle.linuxpackage.LinuxLauncherContract.DEB_VERSION_FILE_NAME
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import javax.inject.Inject

/**
 * Packs the app folder the AppImage is packed from into the Debian package [deb], without Debian's own tools, which
 * other systems lack:
 *
 * - `/opt/<package>`, the app folder, with the file [DEB_VERSION_FILE_NAME] by which the app tells this package from
 *   another one, such as the AUR's, and sees that a newer one has been installed while it runs;
 * - `/usr/bin/<package>`, a link to its launcher;
 * - the desktop entry, the icon and the licence, where Debian looks for them.
 */
abstract class PackDebTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val appDir: DirectoryProperty

    /** Also the command that starts the app. */
    @get:Input
    abstract val packageName: Property<String>

    /** What [appDir]'s desktop entry and icon are named after. */
    @get:Input
    abstract val applicationId: Property<String>

    /** The app's own version, such as `1.16.0-nightly.20332`. */
    @get:Input
    abstract val version: Property<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val licence: RegularFileProperty

    @get:OutputFile
    abstract val deb: RegularFileProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun pack() {
        temporaryDir.deleteRecursively()
        val root = temporaryDir.resolve("root")
        layOut(root)
        val control = temporaryDir.resolve("control").also { it.mkdirs() }
        control.resolve("control").writeText(controlFile(installedKilobytes(root)))
        writeDeb(deb.get().asFile, tar(control, "control.tar.zst"), tar(root, "data.tar.zst"))
        temporaryDir.deleteRecursively()
    }

    private fun layOut(root: File) {
        val name = packageName.get()
        val app = appDir.get().asFile
        val desktopEntry = app.resolve("${applicationId.get()}.desktop")
        val icon = app.resolve("${applicationId.get()}.svg")

        val installed = root.resolve("opt/$name").also { it.mkdirs() }
        val parts = app.listFiles().orEmpty().filter { it != desktopEntry && it != icon && it.name != ".DirIcon" }
        execOperations.exec {
            commandLine(listOf("cp", "-a", "--reflink=auto") + parts.map { it.absolutePath } + installed.absolutePath)
        }
        installed.resolve(DEB_VERSION_FILE_NAME).writeText(version.get())

        val command = root.resolve("usr/bin/$name").also { it.parentFile.mkdirs() }
        Files.createSymbolicLink(command.toPath(), Path.of("/opt/$name/AppRun"))
        root.resolve("usr/share/applications/${desktopEntry.name}").also { it.parentFile.mkdirs() }
            .writeText(desktopEntry.readText().replace("Exec=AppRun", "Exec=$name"))
        icon.copyTo(root.resolve("usr/share/icons/hicolor/scalable/apps/${icon.name}"))
        licence.get().asFile.copyTo(root.resolve("usr/share/doc/$name/copyright"))
    }

    private fun controlFile(installedKilobytes: Long): String = """
        |Package: ${packageName.get()}
        |Version: ${debianVersion(version.get())}
        |Architecture: amd64
        |Maintainer: pa2x2 <pa2x2@users.noreply.github.com>
        |Installed-Size: $installedKilobytes
        |Depends: ${DEPENDENCIES.joinToString(", ")}
        |Section: graphics
        |Priority: optional
        |Homepage: https://katari.kvit.cc
        |Description: Reader and player for comics, books and video
        |
    """.trimMargin()

    /** Debian sorts `1.16.0-nightly.1` after `1.16.0`, and with a tilde before it. */
    private fun debianVersion(version: String): String = version.replaceFirst('-', '~')

    private fun installedKilobytes(root: File): Long =
        root.walkTopDown().filter { it.isFile && !Files.isSymbolicLink(it.toPath()) }.sumOf { it.length() } / 1024

    private fun tar(folder: File, name: String): File {
        val archive = temporaryDir.resolve(name)
        execOperations.exec {
            commandLine(
                "tar",
                "--create",
                "--file", archive.absolutePath,
                // The level the AppImage is packed at
                "--use-compress-program", "zstd -19 -T0",
                "--format=gnu",
                "--sort=name",
                "--owner=0",
                "--group=0",
                "--numeric-owner",
                "--mode=go-w",
                "--directory", folder.absolutePath,
                ".",
            )
        }
        return archive
    }

    /** A Debian package is an `ar` archive of these three files in this order. */
    private fun writeDeb(deb: File, control: File, data: File) {
        deb.outputStream().buffered().use { out ->
            fun member(name: String, size: Long, write: () -> Unit) {
                // Name, time, owner, group, mode and size, each padded to its width
                out.write("%-16s%-12d%-6d%-6d%-8s%-10d`\n".format(name, 0, 0, 0, "100644", size).toByteArray())
                write()
                if (size % 2 == 1L) out.write('\n'.code)
            }
            out.write("!<arch>\n".toByteArray())
            val formatVersion = "2.0\n".toByteArray()
            member("debian-binary", formatVersion.size.toLong()) { out.write(formatVersion) }
            listOf(control, data).forEach { file ->
                member(file.name, file.length()) { file.inputStream().use { it.copyTo(out) } }
            }
        }
    }

    private companion object {
        /**
         * What the runtime's, Chromium's, Skiko's and libmpv's libraries need from the system, and the programs the app
         * starts: `gdbus` from libglib2.0-bin and `xdg-open`. Debian 13 and Ubuntu 24.04 renamed some packages with a
         * `t64` at the end.
         */
        val DEPENDENCIES = listOf(
            "libc6 (>= 2.28)",
            "libstdc++6",
            "libgcc-s1",
            "zlib1g",
            "libasound2t64 | libasound2",
            "libatk1.0-0t64 | libatk1.0-0",
            "libatk-bridge2.0-0t64 | libatk-bridge2.0-0",
            "libatspi2.0-0t64 | libatspi2.0-0",
            "libcairo2",
            "libcups2t64 | libcups2",
            "libdbus-1-3",
            "libdrm2",
            "libegl1",
            "libexpat1",
            "libfontconfig1",
            "libfreetype6",
            "libgbm1",
            "libgl1",
            "libglib2.0-0t64 | libglib2.0-0",
            "libglib2.0-bin",
            "libnspr4",
            "libnss3",
            "libpam0g",
            "libpango-1.0-0",
            "libudev1",
            "libwayland-client0",
            "libwayland-cursor0",
            "libx11-6",
            "libxcb1",
            "libxcomposite1",
            "libxcursor1",
            "libxdamage1",
            "libxext6",
            "libxfixes3",
            "libxi6",
            "libxkbcommon0",
            "libxrandr2",
            "libxrender1",
            "libxtst6",
            "libxxf86vm1",
            "fontconfig",
            "xdg-utils",
        )
    }
}
