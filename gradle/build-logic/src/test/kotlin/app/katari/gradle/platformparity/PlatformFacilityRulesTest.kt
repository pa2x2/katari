package app.katari.gradle.platformparity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlatformFacilityRulesTest {

    @Test
    fun `a desktop class answering a shared contract that isn't a facility is reported unless it is a bound element`() {
        val findings = checkPlatformFacilities(
            FACILITIES + listOf(
                PlatformSource(
                    "desktop/src/main/kotlin/desktop/DesktopClock.kt",
                    """
                        package desktop

                        import feature.Clock
                        import feature.Vibration

                        @ContributesBinding(AppScope::class)
                        class DesktopClock : Clock

                        @ContributesBinding(AppScope::class)
                        class NoVibration : Vibration
                    """.trimIndent(),
                ),
                // Bound to desktop, but a single binding: it stands in for the shared answer all the same.
                PlatformSource(
                    "desktop/src/main/kotlin/desktop/SwingClock.kt",
                    """
                        package desktop

                        import feature.Clock
                        import javax.swing.JFrame

                        @ContributesBinding(AppScope::class)
                        class SwingClock(private val frame: JFrame) : Clock
                    """.trimIndent(),
                ),
                PlatformSource(
                    "desktop/src/main/kotlin/desktop/TrayEngine.kt",
                    """
                        package desktop

                        import feature.Engine
                        import javax.swing.JFrame

                        @ContributesIntoSet(AppScope::class)
                        class TrayEngine(private val frame: JFrame) : Engine
                    """.trimIndent(),
                ),
                PlatformSource(
                    "desktop/src/main/kotlin/desktop/PlainEngine.kt",
                    """
                        package desktop

                        import feature.Engine

                        @ContributesIntoSet(AppScope::class)
                        class PlainEngine : Engine
                    """.trimIndent(),
                ),
            ),
            APP_BUILD_FILES,
            platformApis(desktop = setOf("javax.swing.JFrame")),
            NO_EXCEPTIONS,
        )

        assertEquals(
            listOf(
                "desktop/src/main/kotlin/desktop/DesktopClock.kt:7: DesktopClock answers feature.Clock for desktop " +
                    "only, but feature.Clock isn't a @PlatformFacility; bind its shared implementation instead",
                "desktop/src/main/kotlin/desktop/PlainEngine.kt:6: PlainEngine answers feature.Engine for desktop " +
                    "only, but feature.Engine isn't a @PlatformFacility; bind its shared implementation instead",
                "desktop/src/main/kotlin/desktop/SwingClock.kt:7: SwingClock answers feature.Clock for desktop " +
                    "only, but feature.Clock isn't a @PlatformFacility; bind its shared implementation instead",
            ),
            findings.map { "${it.relativePath}:${it.lineNumber}: ${it.reason}" },
        )
    }

    @Test
    fun `a shared default for a facility is reported`() {
        val findings = checkPlatformFacilities(
            FACILITIES + listOf(
                PlatformSource(
                    "feature/src/commonMain/kotlin/feature/SilentVibration.kt",
                    """
                        package feature

                        class SilentVibration : Vibration

                        @BindingContainer
                        interface VibrationBindings {
                            @Binds
                            val SilentVibration.vibration: Vibration
                        }
                    """.trimIndent(),
                ),
            ),
            APP_BUILD_FILES,
            platformApis(),
            NO_EXCEPTIONS,
        )

        assertEquals(
            listOf(
                "feature/src/commonMain/kotlin/feature/SilentVibration.kt:3: SilentVibration implements the " +
                    "@PlatformFacility feature.Vibration in shared code; each platform implements a facility itself",
                "feature/src/commonMain/kotlin/feature/SilentVibration.kt:7: a shared binding binds the " +
                    "@PlatformFacility feature.Vibration; bind it in each platform's graph",
            ),
            findings.map { "${it.relativePath}:${it.lineNumber}: ${it.reason}" },
        )
    }

    @Test
    fun `a shared type a platform's graph binds alone is reported unless it is marked`() {
        val findings = checkPlatformFacilities(
            FACILITIES + listOf(
                PlatformSource(
                    "feature/src/commonMain/kotlin/feature/Cache.kt",
                    """
                        package feature

                        class Cache(path: String)

                        class Registered<T>(val value: T)

                        @PlatformFacility
                        data class Build(val version: String)
                    """.trimIndent(),
                ),
                PlatformSource(
                    "desktop/src/main/kotlin/desktop/DesktopBindings.kt",
                    """
                        package desktop

                        import feature.Build
                        import feature.Cache
                        import feature.Engine
                        import feature.Registered
                        import javax.swing.JFrame
                        import sql.Driver

                        class Window

                        @BindingContainer
                        object DesktopBindings {
                            @Provides
                            fun cache(window: Window): Cache = Cache(window.path)

                            @Provides
                            fun driver(window: Window): Driver = Driver(window.path)

                            @Provides
                            fun build(): Build = Build("1")

                            @Provides
                            fun frame(): JFrame = JFrame()

                            @Provides
                            fun window(): Registered<Window> = Registered(Window())

                            @Provides
                            @IntoSet
                            fun engine(frame: JFrame): Engine = Engine(frame)
                        }
                    """.trimIndent(),
                ),
            ),
            APP_BUILD_FILES,
            platformApis(
                android = setOf("sql.Driver"),
                desktop = setOf("sql.Driver", "javax.swing.JFrame"),
            ),
            NO_EXCEPTIONS,
        )

        assertEquals(
            listOf("14: desktop binds feature.Cache", "17: desktop binds sql.Driver"),
            findings.map { "${it.lineNumber}: ${it.subject}" },
        )
    }

    @Test
    fun `an entry type's viewer or processor a platform binds neither itself nor as a stand-in is reported`() {
        fun bindings(platform: String, vararg elements: Pair<String, String>) = PlatformSource(
            "feature/src/${platform}Main/kotlin/feature/$platform/Viewers.kt",
            elements.joinToString("\n\n", "package feature.$platform\n\nobject Viewers {\n", "\n}") { (type, element) ->
                "    @Provides\n    @IntoMap\n    @EntryTypeKey(EntryType.$type)\n" +
                    "    fun ${type.lowercase()}$element(): $element = $platform$element()"
            },
        )

        val findings = checkPlatformFacilities(
            FACILITIES + listOf(
                bindings("common", "MANGA" to "EntryDownloadProcessor"),
                bindings("android", "BOOK" to "EntryOpenProcessor", "ANIME" to "EntryOpenProcessor"),
                bindings("desktop", "BOOK" to "EntryOpenProcessor", "ANIME" to "EntryViewerStandIn"),
                bindings("phone", "ANIME" to "EntryOpenProcessor"),
            ),
            APP_BUILD_FILES,
            platformApis(others = arrayOf(PHONE to emptySet())),
            NO_EXCEPTIONS,
        )

        assertEquals(listOf("phone lacks BOOK's EntryOpenProcessor"), findings.map { it.subject })
    }

    @Test
    fun `a facility whose signatures need a JVM is reported`() {
        val findings = checkPlatformFacilities(
            APP_GRAPHS + listOf(
                PlatformSource(
                    "feature/src/commonMain/kotlin/feature/Folders.kt",
                    """
                        package feature

                        import java.io.File
                        import java.util.Locale

                        @PlatformFacility
                        interface Folders {
                            val root: File

                            fun load(loader: (ClassLoader) -> String): AutoCloseable

                            fun name(): String {
                                val locale: Locale = Locale.ROOT
                                return locale.language
                            }
                        }

                        class Unmarked(val file: File)
                    """.trimIndent(),
                ),
            ),
            APP_BUILD_FILES,
            platformApis(
                desktop = setOf("java.lang.ClassLoader", "java.lang.String", "java.lang.AutoCloseable"),
            ),
            NO_EXCEPTIONS,
        )

        assertEquals(
            listOf("feature.Folders names java.io.File", "feature.Folders names java.lang.ClassLoader"),
            findings.map { it.subject },
        )
    }

    // A line left behind after its code is fixed would let the same code come back unseen.
    @Test
    fun `an exception holds for its finding alone and is reported once nothing needs it`() {
        val exceptions =
            PlatformExceptions("exceptions.txt", "# Older than the rule\ndesktop binds A\n\ndesktop binds B\n")
        val findings = listOf("desktop binds A", "desktop binds C").map { PlatformFinding("Bindings.kt", 1, it, it) }

        assertEquals(
            listOf(
                "Bindings.kt:1: desktop binds C",
                "exceptions.txt:4: \"desktop binds B\" no longer holds; remove the line",
            ),
            exceptions.apply(findings).map { "${it.relativePath}:${it.lineNumber}: ${it.reason}" },
        )
    }

    private companion object {
        val FACILITIES = APP_GRAPHS + listOf(
            PlatformSource(
                "feature/src/commonMain/kotlin/feature/Contracts.kt",
                """
                    package feature

                    interface Clock

                    interface Engine

                    @PlatformFacility
                    interface Vibration
                """.trimIndent(),
            ),
        )
    }
}
