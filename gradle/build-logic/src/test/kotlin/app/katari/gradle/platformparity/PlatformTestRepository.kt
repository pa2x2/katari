package app.katari.gradle.platformparity

/** A shared module that both apps depend on: the smallest layout the rules can tell platforms apart in. */
internal val APP_BUILD_FILES = listOf(
    PlatformBuildFile("feature", "plugins {\n    alias(katari.plugins.kotlin.multiplatform)\n}"),
    PlatformBuildFile(
        "app",
        "plugins {\n    alias(katari.plugins.android.application)\n}\n\n" +
            "dependencies {\n    implementation(projects.feature)\n}",
    ),
    PlatformBuildFile(
        "desktop",
        "plugins {\n    alias(katari.plugins.desktop.application)\n}\n\n" +
            "dependencies {\n    implementation(projects.feature)\n}",
    ),
)

/** The graphs that make `app` and `desktop` hosts. */
internal val APP_GRAPHS = listOf(
    PlatformSource(
        "app/src/main/java/app/di/AppGraph.kt",
        "package app.di\n\n@DependencyGraph(AppScope::class)\ninterface AppGraph",
    ),
    PlatformSource(
        "desktop/src/main/kotlin/desktop/di/DesktopGraph.kt",
        "package desktop.di\n\n@DependencyGraph(AppScope::class)\ninterface DesktopGraph",
    ),
)

/** A platform the repository doesn't have, which the rules have to hold for all the same. */
internal val PHONE = Platform("phone")

internal fun platformApis(
    android: Set<String> = emptySet(),
    desktop: Set<String> = emptySet(),
    vararg others: Pair<Platform, Set<String>>,
) = PlatformApis(
    platforms = (mapOf(Platform.ANDROID to android, Platform.DESKTOP to desktop) + others)
        .mapValues { (_, classes) -> PlatformApiNames(classes, callables = emptySet()) },
    androidStandIns = PlatformApiNames.EMPTY,
)

internal val NO_EXCEPTIONS = PlatformExceptions("exceptions.txt", "")
