package app.katari.gradle.desktop

/** A system and an architecture the desktop app's native libraries and packages are built for. */
enum class DesktopTarget(
    val system: DesktopSystem,
    /** What `os.arch` is there. */
    private val osArchitectures: Set<String>,
    /** How the names of its tasks end, as in `buildNcnnLibraryLinuxX64`. */
    val taskSuffix: String,
    /** How PDFium's and Skiko's builds for it are named. */
    val libraryBuild: String,
    /** The folder of a jar JNA takes native libraries for it from. */
    val jnaFolder: String,
    /** How zstd-kmp names its architecture. */
    val zstdFolder: String,
    val cmakeSystem: String,
    val cmakeProcessor: String,
    private val libraryPrefix: String,
    private val libraryExtension: String,
) {
    LINUX_X64(
        system = DesktopSystem.LINUX,
        osArchitectures = setOf("amd64", "x86_64"),
        taskSuffix = "LinuxX64",
        libraryBuild = "linux-x64",
        jnaFolder = "linux-x86-64",
        zstdFolder = "amd64",
        cmakeSystem = "Linux",
        cmakeProcessor = "x86_64",
        libraryPrefix = "lib",
        libraryExtension = "so",
    ),
    ;

    /** The file of the native library [name]. */
    fun libraryFile(name: String): String = "$libraryPrefix$name.$libraryExtension"

    companion object {
        /** What this machine can package the app for and run it as; null where it can't package it. */
        val current: DesktopTarget? = entries.find {
            it.system == DesktopSystem.current && System.getProperty("os.arch") in it.osArchitectures
        }
    }
}
