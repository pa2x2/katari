package app.katari.gradle.platformparity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlatformPlacementRulesTest {

    @Test
    fun `a file written for two platforms alike is reported, even where it implements a facility`() {
        fun vibration(sourceSet: String, name: String, note: String) = PlatformSource(
            "feature/src/$sourceSet/kotlin/feature/$name.kt",
            """
                package feature

                /** $note */
                class SilentVibration : Vibration {
                    override val name = "$name"
                }
            """.trimIndent(),
        )
        val findings = checkPlatformPlacement(
            APP_GRAPHS + listOf(
                PlatformSource(
                    "feature/src/commonMain/kotlin/feature/Vibration.kt",
                    "package feature\n\n@PlatformFacility\ninterface Vibration",
                ),
                vibration("androidMain", "Silent", "Android's."),
                vibration("desktopMain", "Silent", "The desktop's."),
                // Alike but for what it says
                vibration("androidMain", "Quiet", "Android's."),
                vibration("desktopMain", "Still", "The desktop's."),
            ),
            buildFiles = APP_BUILD_FILES,
            apis = platformApis(),
        )

        assertEquals(
            listOf("androidMain", "desktopMain").map { sourceSet ->
                "feature/src/$sourceSet/kotlin/feature/Silent.kt: the same file is written for android and desktop, " +
                    "and needs nothing of either; keep one in commonMain"
            },
            findings.map { "${it.relativePath}: ${it.reason}" },
        )
    }

    @Test
    fun `a worker outside the background work engine is reported`() {
        fun worker(path: String, name: String) = PlatformSource(
            path,
            """
                class $name(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
                    override suspend fun doWork(): Result = Result.success()
                }
            """.trimIndent(),
        )
        val findings = checkPlatformPlacement(
            listOf(
                worker("app/src/main/java/app/work/WalkJob.kt", "WalkJob"),
                worker("app/src/test/java/app/work/TestJob.kt", "TestJob"),
                worker("core/background-work/src/androidMain/kotlin/work/BackgroundWorkJob.kt", "BackgroundWorkJob"),
            ),
            buildFiles = APP_BUILD_FILES + PlatformBuildFile(
                "core/background-work",
                "plugins {\n    alias(katari.plugins.kotlin.multiplatform)\n}",
            ),
            apis = platformApis(),
        )

        assertEquals(
            listOf(
                "app/src/main/java/app/work/WalkJob.kt:1: WalkJob is a WorkManager worker, which only Android runs; " +
                    "make it a BackgroundTask in shared code and enqueue it through BackgroundWork",
            ),
            findings.map { "${it.relativePath}:${it.lineNumber}: ${it.reason}" },
        )
    }

    @Test
    fun `a class answering a shared contract with nothing only its platform has is reported`() {
        val findings = checkPlatformPlacement(
            APP_GRAPHS + listOf(
                PlatformSource("feature/src/commonMain/kotlin/feature/Clock.kt", "package feature\n\ninterface Clock"),
                PlatformSource(
                    "feature/src/commonMain/kotlin/feature/Vibration.kt",
                    """
                        package feature

                        @PlatformFacility
                        interface Vibration
                    """.trimIndent(),
                ),
                PlatformSource(
                    "app/src/main/java/app/WallClock.kt",
                    """
                        package app

                        import feature.Clock

                        class WallClock : Clock
                    """.trimIndent(),
                ),
                PlatformSource(
                    "app/src/main/java/app/Uptime.kt",
                    """
                        package app

                        import android.os.SystemClock

                        internal fun uptime(): Long = SystemClock.uptimeMillis()
                    """.trimIndent(),
                ),
                // The phone has no Timer, but the desktop has, so Android needn't keep the class to itself.
                PlatformSource(
                    "app/src/main/java/app/TimerClock.kt",
                    """
                        package app

                        import feature.Clock
                        import java.util.Timer

                        class TimerClock(private val timer: Timer) : Clock
                    """.trimIndent(),
                ),
                PlatformSource(
                    "feature/src/desktopMain/kotlin/feature/TickingClock.kt",
                    "package feature\n\nclass TickingClock : Clock",
                ),
                // Bound through the helper beside it, which needs Android.
                PlatformSource(
                    "app/src/main/java/app/UptimeClock.kt",
                    """
                        package app

                        import feature.Clock

                        class UptimeClock : Clock {
                            fun now() = uptime()
                        }
                    """.trimIndent(),
                ),
                PlatformSource(
                    "app/src/main/java/app/NoVibration.kt",
                    """
                        package app

                        import feature.Vibration

                        object NoVibration : Vibration
                    """.trimIndent(),
                ),
            ),
            buildFiles = APP_BUILD_FILES,
            apis = platformApis(
                android = setOf("android.os.SystemClock", "java.util.Timer"),
                desktop = setOf("java.util.Timer"),
                PHONE to emptySet(),
            ),
        )

        assertEquals(
            listOf(
                "app/src/main/java/app/TimerClock.kt:6: TimerClock implements the shared feature.Clock but needs " +
                    "nothing only android has; move TimerClock.kt to commonMain",
                "app/src/main/java/app/WallClock.kt:5: WallClock implements the shared feature.Clock but needs " +
                    "nothing only android has; move WallClock.kt to commonMain",
                "feature/src/desktopMain/kotlin/feature/TickingClock.kt:3: TickingClock implements the shared " +
                    "feature.Clock but needs nothing only desktop has; move TickingClock.kt to commonMain",
            ),
            findings.map { "${it.relativePath}:${it.lineNumber}: ${it.reason}" },
        )
    }

    @Test
    fun `a desktop binding that names nothing only desktop has is reported`() {
        val findings = checkPlatformPlacement(
            APP_GRAPHS + listOf(
                PlatformSource(
                    "feature/src/commonMain/kotlin/feature/Clock.kt",
                    """
                        package feature

                        interface Clock

                        interface Tray

                        class SystemClock : Clock
                    """.trimIndent(),
                ),
                PlatformSource(
                    "desktop/src/main/kotlin/desktop/DesktopTray.kt",
                    "package desktop\n\nclass DesktopTray(val frame: javax.swing.JFrame) : feature.Tray",
                ),
                PlatformSource(
                    "desktop/src/main/kotlin/desktop/DesktopBindings.kt",
                    """
                        package desktop

                        import feature.Clock
                        import feature.SystemClock
                        import feature.Tray
                        import javax.swing.JFrame

                        @BindingContainer
                        interface DesktopBindings {
                            @Binds
                            val SystemClock.clock: Clock

                            @Binds
                            val DesktopTray.tray: Tray

                            companion object {
                                @Provides
                                fun frame(): JFrame = JFrame()
                            }
                        }
                    """.trimIndent(),
                ),
            ),
            buildFiles = APP_BUILD_FILES,
            apis = platformApis(desktop = setOf("javax.swing.JFrame")),
        )

        assertEquals(
            listOf(
                "desktop/src/main/kotlin/desktop/DesktopBindings.kt:10: this binding names nothing only desktop " +
                    "has; provide it from a shared container",
            ),
            findings.map { "${it.relativePath}:${it.lineNumber}: ${it.reason}" },
        )
    }

    @Test
    fun `an operating system named outside the module that answers for it is reported`() {
        fun jvmModule(path: String, vararg dependencies: String) = PlatformBuildFile(
            path,
            "plugins {\n    alias(katari.plugins.kotlin.jvm)\n}\n\ndependencies {\n" +
                dependencies.joinToString("") { "    implementation(projects.$it)\n" } + "}",
        )
        val findings = checkPlatformPlacement(
            listOf(
                PlatformSource(
                    "host/src/main/kotlin/host/Graph.kt",
                    """
                        package host

                        @DependencyGraph
                        interface Graph

                        // Linux keeps it in "/etc/os-release"
                        val runsOnLinux = System.getProperty("os.name") == "Linux"
                        val settings = System.getenv("XDG_CONFIG_HOME")
                        val player = Native.load("libmpv.so.2", Player::class.java)
                        val page = "https://example.org/usr/index.html"
                    """.trimIndent(),
                ),
                PlatformSource(
                    "contracts/src/main/kotlin/contracts/DesktopSystem.kt",
                    "package contracts\n\ninterface DesktopSystem",
                ),
                PlatformSource(
                    "linux/src/main/kotlin/linux/LinuxSystem.kt",
                    "package linux\n\nclass LinuxSystem : DesktopSystem\n\nval release = File(\"/etc/os-release\")",
                ),
                PlatformSource(
                    "speech/src/main/kotlin/speech/Socket.kt",
                    "package speech\n\nval socket = System.getenv(\"XDG_RUNTIME_DIR\")",
                ),
                PlatformSource(
                    "player/src/main/kotlin/player/Cards.kt",
                    "package player\n\nval cards = File(\"/dev/dri\")",
                ),
            ),
            buildFiles = listOf(
                jvmModule("host", "contracts", "player", "linux"),
                jvmModule("contracts"),
                // Both the app and its Linux module have the player; only the latter has the speech service
                jvmModule("linux", "contracts", "player", "speech"),
                jvmModule("speech"),
                jvmModule("player"),
            ),
            apis = platformApis(),
        )

        assertEquals(
            listOf(
                "host/build.gradle.kts:1: depends on linux",
                "host/src/main/kotlin/host/Graph.kt:7: os.name belongs to one operating system",
                "host/src/main/kotlin/host/Graph.kt:8: XDG_CONFIG_HOME belongs to one operating system",
                "host/src/main/kotlin/host/Graph.kt:9: libmpv.so belongs to one operating system",
                "player/src/main/kotlin/player/Cards.kt:3: /dev/dri belongs to one operating system",
            ),
            findings.map {
                "${it.relativePath}:${it.lineNumber}: ${it.reason.substringBefore(';').substringBefore(',')}"
            },
        )
    }

    @Test
    fun `code no platform rule would read is reported`() {
        val findings = checkPlatformPlacement(
            listOf(
                "feature/src/phoneMain/kotlin/feature/PhoneClock.kt",
                "feature/src/phoneMain/kotlin/feature/PhoneTray.kt",
                "feature/src/phoneTest/kotlin/feature/PhoneClockTest.kt",
                "feature/src/desktopMain/kotlin/feature/DesktopClock.kt",
                "feature/src/alternative/desktopMain/kotlin/feature/OtherClock.kt",
                "feature/src/added/kotlin/feature/AddedClock.kt",
                "feature/src/stray/kotlin/feature/StrayClock.kt",
                "phone/src/main/kotlin/phone/Main.kt",
                "gradle/build-logic/src/main/kotlin/Plugin.kt",
            ).map { PlatformSource(it, "package feature") },
            buildFiles = listOf(
                PlatformBuildFile(
                    "feature",
                    "plugins {\n    alias(katari.plugins.kotlin.multiplatform)\n}\n\n" +
                        "kotlin.sourceSets.androidMain { kotlin.srcDir(\"src/added/kotlin\") }",
                ),
                PlatformBuildFile("phone", "plugins {\n    alias(libs.plugins.phone)\n}"),
            ),
            apis = platformApis(),
        )

        assertEquals(
            listOf("feature/src/phoneMain", "feature/src/stray", "phone/src/main"),
            findings.map { it.reason.substringAfter("can't read ").substringBefore(':') },
        )
    }
}
