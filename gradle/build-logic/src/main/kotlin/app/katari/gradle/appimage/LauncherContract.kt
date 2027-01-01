package app.katari.gradle.appimage

/**
 * What the AppImage's launcher script, which [AssembleAppDirTask] writes, and the desktop app agree on. The app reads
 * the same values from the `LauncherContract` that [app.katari.gradle.tasks.GenerateDesktopBuildInfoTask] generates
 * from these.
 */
internal object LauncherContract {
    /** The argument that starts the app hidden in the tray, for which the launcher shows no splash. */
    const val START_IN_TRAY_ARGUMENT = "--start-in-tray"

    /** The argument that has the app build its class data archive and end, for which the launcher shows no splash. */
    const val BUILD_CLASS_DATA_ARGUMENT = "--build-class-data"

    /** How the argument starts that has the app check the user's sign-in and end, for which the launcher shows no splash. */
    const val SIGN_IN_CHECK_ARGUMENT_PREFIX = "--sign-in-check="

    /**
     * The file name of the socket the running app answers later launches on, in its runtime directory. The launcher
     * shows no splash while it is there.
     */
    const val INSTANCE_SOCKET_FILE_NAME = "instance.socket"

    /** The system property the launcher passes the build's class data folder in. */
    const val CLASS_DATA_PROPERTY = "katari.classData"

    /**
     * The system property the launcher passes the file that starts the app again in: the AppImage, or, where the app
     * runs from a folder instead, as a system package installs it, the launcher by the path it was started by.
     */
    const val PROGRAM_PROPERTY = "katari.program"

    /**
     * The file beside the launcher that only Katari's own Debian package has, holding the app version it installed. The
     * package manager replaces it with the rest of the package, so a running app sees the version that took its place.
     */
    const val DEB_VERSION_FILE_NAME = "deb-version"
}
