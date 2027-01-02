package app.katari.desktop.linux.autostart

import app.katari.desktop.application.DesktopAppVariant
import app.katari.desktop.autostart.DesktopLoginStart
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.deleteIfExists
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText
import kotlin.io.path.writeText

/**
 * The app's [AutostartEntry] in the user's XDG autostart [folder]. The entry is the setting: the desktop's settings
 * turn it off in the file itself, so the app reads it again rather than remembering what it wrote.
 */
internal class XdgAutostart(folder: Path) : DesktopLoginStart {
    private val file = folder.resolve("${DesktopAppVariant.current.applicationId}.desktop")

    override fun isOn(): Boolean = read()?.let(AutostartEntry::isOwnAndEnabled) == true

    override fun write(program: Path) {
        val text = AutostartEntry.text(
            program = program,
            name = DesktopAppVariant.current.displayName,
            icon = DesktopAppVariant.current.applicationId,
        )
        if (read() == text) return
        try {
            Files.createDirectories(file.parent)
            // Beside the entry and moved over it, so the desktop never reads half an entry
            val next = file.resolveSibling(".${file.fileName}.next")
            next.writeText(text)
            Files.move(next, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e) { "Couldn't write the login start entry $file" }
        }
    }

    override fun remove() {
        if (read()?.let(AutostartEntry::isOwn) != true) return
        try {
            file.deleteIfExists()
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e) { "Couldn't remove the login start entry $file" }
        }
    }

    private fun read(): String? = try {
        if (file.isRegularFile()) file.readText() else null
    } catch (e: IOException) {
        logcat(LogPriority.WARN, e) { "Couldn't read the login start entry $file" }
        null
    }
}
