package app.katari.desktop.storage

import java.nio.file.Path

/** A test's temporary directory as every directory of the desktop app. */
internal class TemporaryDesktopDirectories(private val directory: Path) : DesktopDirectories {
    override val data: Path = directory
    override val configuration: Path = directory
    override val cache: Path = directory
    override val state: Path = directory
    override val runtime: Path = directory
    override val autostart: Path = directory
    override val home: Path = directory
    override val pictures: Path = directory
}
