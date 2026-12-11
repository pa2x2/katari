package app.katari.core.common.platform

/**
 * Marks code that speaks to Linux itself: its D-Bus services, its native libraries, its files and conventions. Such code
 * is reached only through a [DesktopOperatingSystem.LINUX] branch, so that another operating system can be added beside
 * it without hunting for what assumed Linux: the declaration that switches opts in with `@OptIn(LinuxApi::class)`, and
 * code built on marked code carries the marker itself. `checkPlatformPlacement` keeps the opt-in on such switches.
 */
@RequiresOptIn(
    message = "Linux-only: reach it through a DesktopOperatingSystem.LINUX branch, or mark the code using it @LinuxApi",
    level = RequiresOptIn.Level.ERROR,
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY, AnnotationTarget.TYPEALIAS)
annotation class LinuxApi
