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

                        @ContributesBinding(AppScope::class)
                        class TimedVibration : Vibration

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
        )

        assertEquals(
            listOf(
                "feature/src/commonMain/kotlin/feature/SilentVibration.kt:6: a shared binding binds the " +
                    "@PlatformFacility feature.Vibration; bind it in each platform's graph",
                "feature/src/commonMain/kotlin/feature/SilentVibration.kt:10: a shared binding binds the " +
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
        )

        assertEquals(
            listOf("14: the desktop graph binds feature.Cache", "17: the desktop graph binds sql.Driver"),
            findings.map { "${it.lineNumber}: ${it.reason.substringBefore(" alone")}" },
        )
    }

    @Test
    fun `an entry type's processor only some platforms bind is reported`() {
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
                bindings("desktop", "BOOK" to "EntryOpenProcessor", "ANIME" to "EntryOpenProcessor"),
                bindings("phone", "ANIME" to "EntryOpenProcessor"),
            ),
            APP_BUILD_FILES,
            platformApis(others = arrayOf(PHONE to emptySet())),
        )

        assertEquals(
            listOf("BOOK's EntryOpenProcessor is bound on android, but phone"),
            findings.map { it.reason.substringBefore(" doesn't bind") },
        )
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
        )

        assertEquals(
            listOf("feature.Folders names java.io.File", "feature.Folders names java.lang.ClassLoader"),
            findings.map { it.reason.substringAfter("@PlatformFacility ").substringBefore(",") },
        )
    }

    @Test
    fun `an optional facility whose answer nothing reads, or that no platform has, is reported`() {
        val findings = checkPlatformFacilities(
            APP_GRAPHS + listOf(
                PlatformSource(
                    "feature/src/commonMain/kotlin/feature/Extras.kt",
                    """
                        package feature

                        @OptionalPlatformFacility
                        interface ShareSheet

                        @OptionalPlatformFacility
                        interface AudioFocus

                        @OptionalPlatformFacility
                        interface Torch
                    """.trimIndent(),
                ),
                PlatformSource(
                    "desktop/src/main/kotlin/desktop/ExtrasBindings.kt",
                    """
                        package desktop

                        import feature.AudioFocus
                        import feature.ShareSheet

                        @BindingContainer
                        interface ExtrasBindings {
                            @Binds
                            val DesktopShareSheet.shareSheet: ShareSheet?

                            @Binds
                            val DesktopAudioFocus.audioFocus: AudioFocus
                        }

                        class DesktopShareSheet : ShareSheet

                        class DesktopAudioFocus : AudioFocus
                    """.trimIndent(),
                ),
            ),
            APP_BUILD_FILES,
            platformApis(),
        )

        assertEquals(
            listOf(
                "desktop/src/main/kotlin/desktop/ExtrasBindings.kt:11: nothing reads this answer to the " +
                    "@OptionalPlatformFacility feature.AudioFocus; bind it as nullable, AudioFocus?",
                "feature/src/commonMain/kotlin/feature/Extras.kt:10: no platform binds the @OptionalPlatformFacility " +
                    "feature.Torch, so what the app offers through it never shows",
            ),
            findings.map { "${it.relativePath}:${it.lineNumber}: ${it.reason}" },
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
