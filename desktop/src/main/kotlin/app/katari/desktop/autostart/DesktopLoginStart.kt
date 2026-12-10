package app.katari.desktop.autostart

import java.nio.file.Path

/**
 * How the operating system starts a program at the user's login, which [LoginStart] turns on and off. Each operating
 * system has its own, chosen in `LoginStartBindings`: [XdgAutostart] on Linux. Its calls read and write the system's
 * settings, so they block.
 */
internal interface DesktopLoginStart {
    /**
     * Whether the system starts the app at login: the app's own registration is there and the system's settings
     * haven't turned it off since.
     */
    fun isOn(): Boolean

    /** Has the system start [program] hidden in the tray at login, replacing an earlier registration of the app's. */
    fun write(program: Path)

    /** Takes the app's own registration away, leaving any the user made. */
    fun remove()
}
