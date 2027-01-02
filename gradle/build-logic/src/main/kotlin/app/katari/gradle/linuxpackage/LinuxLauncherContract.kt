package app.katari.gradle.linuxpackage

/** What the Linux packages and the app's Linux module agree on, besides the `LauncherContract` of every system. */
object LinuxLauncherContract {
    /**
     * The file name of the socket the running app answers later launches on, in its runtime directory. The launcher
     * shows no splash while it is there.
     */
    internal const val INSTANCE_SOCKET_FILE_NAME = "instance.socket"

    /**
     * The file beside the launcher that only Katari's own Debian package has, holding the app version it installed. The
     * package manager replaces it with the rest of the package, so a running app sees the version that took its place.
     */
    internal const val DEB_VERSION_FILE_NAME = "deb-version"

    /** These by their names, for the object generated into the app. */
    val constants: Map<String, String> = mapOf(
        "INSTANCE_SOCKET_FILE_NAME" to INSTANCE_SOCKET_FILE_NAME,
        "DEB_VERSION_FILE_NAME" to DEB_VERSION_FILE_NAME,
    )
}
