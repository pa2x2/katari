package app.katari.desktop.autostart

import app.katari.desktop.application.installation.AppInstallation
import app.katari.desktop.tray.TrayPreferences
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Starting the app at the user's login, hidden in the tray, through the operating system's [DesktopLoginStart], where
 * the installation has a program that outlasts this run ([AppInstallation.loginProgram]). The system's registration
 * is the setting, so it follows what the system's settings change. Starting in the tray needs the tray, so turning
 * [TrayPreferences.keepRunningInTray] off takes the registration away.
 */
@SingleIn(AppScope::class)
@Inject
class LoginStart internal constructor(
    private val system: DesktopLoginStart,
    installation: AppInstallation,
    private val trayPreferences: TrayPreferences,
) {
    private val program = installation.loginProgram
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val changes = Mutex()
    private val on = MutableStateFlow(false)

    /** Whether the app can start at login from where it runs; Settings leaves the switch out where it can't. */
    val isOffered: Boolean = program != null

    /** Whether the system starts the app at login, as of the last look at its registration. */
    val isOn: StateFlow<Boolean> = on.asStateFlow()

    /**
     * Points a registration that is on at this run's program, which a moved AppImage left behind, and takes the
     * registration away whenever keeping the app running in the tray turns off.
     */
    fun start() {
        scope.launch {
            changes.withLock {
                reload()
                if (on.value) write()
            }
            trayPreferences.keepRunningInTray.changes().filter { !it }.collect { set(false) }
        }
    }

    /** Looks at the registration again, as the system's settings may have changed it since. */
    fun refresh() {
        scope.launch { changes.withLock { reload() } }
    }

    /** Registers the app, or takes its own registration away. */
    fun set(start: Boolean) {
        scope.launch {
            changes.withLock {
                if (start) write() else system.remove()
                reload()
            }
        }
    }

    private fun reload() {
        on.value = program != null && system.isOn()
    }

    private fun write() {
        program?.let(system::write)
    }
}
