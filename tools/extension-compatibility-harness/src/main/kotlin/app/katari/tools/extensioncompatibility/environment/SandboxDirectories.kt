package app.katari.tools.extensioncompatibility.environment

import app.katari.desktop.storage.DesktopDirectories
import java.nio.file.Path
import kotlin.io.path.createDirectories

/** The app's folders, all under [root], which stands for the user's home. */
internal class SandboxDirectories(root: Path) : DesktopDirectories {
    override val data: Path = root.resolve("data").createDirectories()
    override val configuration: Path = root.resolve("config").createDirectories()
    override val cache: Path = root.resolve("cache").createDirectories()
    override val state: Path = root.resolve("state").createDirectories()
    override val runtime: Path = root.resolve("runtime").createDirectories()
    override val home: Path = root
    override val pictures: Path? = null
}
