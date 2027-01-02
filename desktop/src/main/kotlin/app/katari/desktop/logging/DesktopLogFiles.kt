package app.katari.desktop.logging

import app.katari.core.common.logging.LogFiles
import app.katari.desktop.storage.DesktopDirectories
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import okio.Path.Companion.toOkioPath

@Inject
@SingleIn(AppScope::class)
class DesktopLogFiles(directories: DesktopDirectories) : LogFiles(directories.state.resolve("logs").toOkioPath())
