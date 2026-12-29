package app.katari.desktop.dbus

import app.katari.core.common.platform.LinuxApi
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

private val MACHINE_ID_FILES = listOf(Path.of("/etc/machine-id"), Path.of("/var/lib/dbus/machine-id"))

/** The ID the system was given when it was installed, which D-Bus and systemd share; null on one that has none. */
@LinuxApi
internal fun linuxMachineId(): String? = MACHINE_ID_FILES.firstNotNullOfOrNull { file ->
    try {
        Files.readString(file).trim().takeIf(String::isNotEmpty)
    } catch (_: IOException) {
        null
    }
}
