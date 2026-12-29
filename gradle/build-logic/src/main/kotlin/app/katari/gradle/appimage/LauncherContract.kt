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

    /**
     * The file name of the socket the running app answers later launches on, in its runtime directory. The launcher
     * shows no splash while it is there.
     */
    const val INSTANCE_SOCKET_FILE_NAME = "instance.socket"

    /** The system property the launcher passes the build's class data folder in. */
    const val CLASS_DATA_PROPERTY = "katari.classData"
}
