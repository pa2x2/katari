package app.katari.gradle.desktoppackage

/**
 * What the launcher of the app's packages and the app agree on. The app reads the same values from the
 * `LauncherContract` generated into it from these.
 */
object LauncherContract {
    /** The argument that starts the app hidden in the tray, for which the launcher shows no splash. */
    internal const val START_IN_TRAY_ARGUMENT = "--start-in-tray"

    /** The argument that has the app build its class data archive and end, for which the launcher shows no splash. */
    internal const val BUILD_CLASS_DATA_ARGUMENT = "--build-class-data"

    /**
     * How the argument starts that has the app check the user's sign-in and end, for which the launcher shows no
     * splash.
     */
    internal const val SIGN_IN_CHECK_ARGUMENT_PREFIX = "--sign-in-check="

    /** The system property the launcher passes the build's class data folder in. */
    internal const val CLASS_DATA_PROPERTY = "katari.classData"

    /**
     * The system property the launcher passes the file that starts the app again in: the package itself where
     * the app runs from one file, as an AppImage, else the launcher by the path it was started by.
     */
    internal const val PROGRAM_PROPERTY = "katari.program"

    /** These by their names, for the object generated into the app. */
    val constants: Map<String, String> = mapOf(
        "START_IN_TRAY_ARGUMENT" to START_IN_TRAY_ARGUMENT,
        "BUILD_CLASS_DATA_ARGUMENT" to BUILD_CLASS_DATA_ARGUMENT,
        "SIGN_IN_CHECK_ARGUMENT_PREFIX" to SIGN_IN_CHECK_ARGUMENT_PREFIX,
        "CLASS_DATA_PROPERTY" to CLASS_DATA_PROPERTY,
        "PROGRAM_PROPERTY" to PROGRAM_PROPERTY,
    )
}
