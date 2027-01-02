package app.katari.desktop.work

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.work.BackgroundTask
import app.katari.core.work.inprocess.InProcessWork
import app.katari.core.work.inprocess.PersistedWork
import app.katari.desktop.storage.DesktopDirectories
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import okio.Path.Companion.toOkioPath

/** The app's own engine, as desktops have no scheduler an app can hand work to. It runs on in the tray. */
@Inject
@SingleIn(AppScope::class)
class DesktopBackgroundWork(
    @AppCoroutineScope scope: CoroutineScope,
    network: NetworkConnectivity,
    directories: DesktopDirectories,
    tasks: Map<String, () -> BackgroundTask>,
) : InProcessWork(scope, network, PersistedWork(directories.state.resolve("work.json").toOkioPath()), tasks)
