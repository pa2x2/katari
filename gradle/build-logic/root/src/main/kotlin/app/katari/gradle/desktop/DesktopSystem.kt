package app.katari.gradle.desktop

/** An operating system the desktop app runs on, as the build tells it apart. */
enum class DesktopSystem(
    /** What `os.name` starts with there. */
    private val osName: String,
    /** The project that answers what the app asks of this system, and that only a build for it has. */
    val module: String,
    /** How the JetBrains Runtime's archives name it. */
    val jetBrainsRuntimeName: String,
    /** What the app's JVM is started with there, besides what it is started with everywhere. */
    val jvmArguments: List<String>,
) {
    LINUX(
        osName = "Linux",
        module = ":desktop:linux",
        jetBrainsRuntimeName = "linux",
        // The X11 toolkit's window class, which the app names after its desktop entry (X11WindowClass)
        jvmArguments = listOf("--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED"),
    ),
    ;

    companion object {
        /** The system this build runs on; null where the desktop app runs on none yet, while the rest still builds. */
        val current: DesktopSystem? = entries.find { System.getProperty("os.name").startsWith(it.osName) }
    }
}
