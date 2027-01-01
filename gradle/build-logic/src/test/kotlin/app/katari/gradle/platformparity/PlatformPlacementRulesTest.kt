package app.katari.gradle.platformparity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlatformPlacementRulesTest {

    @Test
    fun `a worker that holds its own loop or helpers is reported, one that adapts a shared runner is not`() {
        val findings = checkPlatformPlacement(
            listOf(
                PlatformSource(
                    "app/src/main/java/app/work/WalkJob.kt",
                    """
                        package app.work

                        class WalkJob(private val context: Context, params: WorkerParameters) :
                            CoroutineWorker(context, params) {
                            @Inject
                            private lateinit var walks: WalkRepository

                            override suspend fun doWork(): Result {
                                walks.getAll().forEach { walk(it) }
                                return Result.success()
                            }

                            private suspend fun walk(entry: Entry) {
                                while (entry.hasMore()) entry.next()
                            }

                            private companion object {
                                const val MAX_ATTEMPTS = 8
                                val running = mutableMapOf<String, Job>()
                            }
                        }
                    """.trimIndent(),
                ),
                PlatformSource(
                    "app/src/main/java/app/work/ThinJob.kt",
                    """
                        package app.work

                        /** Runs the shared walk; "for (each) entry" in a comment or string is no loop. */
                        class ThinJob(private val context: Context, params: WorkerParameters) :
                            CoroutineWorker(context, params) {
                            @Inject
                            private lateinit var walk: WalkPendingChapterLists

                            private val notifier = WalkNotifier(context)

                            init {
                                context.appGraph.inject(this)
                            }

                            override suspend fun doWork(): Result {
                                logcat { "for (each) entry" }
                                return when (walk.await(runAttemptCount)) {
                                    WorkOutcome.Done -> Result.success()
                                    else -> Result.retry()
                                }
                            }

                            companion object {
                                internal const val KEY_PROFILE = "profile"
                            }
                        }
                    """.trimIndent(),
                ),
                PlatformSource(
                    "app/src/test/java/app/work/TestJob.kt",
                    """
                        class TestJob(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
                            private fun helper() = listOf(1).map { it }
                        }
                    """.trimIndent(),
                ),
            ),
            buildFiles = APP_BUILD_FILES,
            apis = platformApis(),
            exceptions = NO_EXCEPTIONS,
        )

        assertEquals(
            listOf(
                "app/src/main/java/app/work/WalkJob.kt:9: WalkJob loops (forEach); move the loop into the shared " +
                    "runner the worker calls",
                "app/src/main/java/app/work/WalkJob.kt:13: WalkJob declares the function walk; move it into the " +
                    "shared runner the worker calls",
                "app/src/main/java/app/work/WalkJob.kt:14: WalkJob loops (while); move the loop into the shared " +
                    "runner the worker calls",
                "app/src/main/java/app/work/WalkJob.kt:19: WalkJob's companion holds more than const values; keep " +
                    "state and helpers in shared code",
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
            exceptions = NO_EXCEPTIONS,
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
            exceptions = NO_EXCEPTIONS,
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
    fun `Linux code opted in to anywhere but an operating system switch is reported`() {
        val findings = checkPlatformPlacement(
            listOf(
                PlatformSource(
                    "desktop/src/main/kotlin/app/di/PowerBindings.kt",
                    """
                        package app.di

                        object PowerBindings {
                            // A comment naming @OptIn(LinuxApi::class) is no opt-in.
                            @Provides
                            @SingleIn(AppScope::class)
                            @OptIn(LinuxApi::class)
                            fun powerSource(
                                operatingSystem: DesktopOperatingSystem,
                            ): PowerSource = when (operatingSystem) {
                                DesktopOperatingSystem.LINUX -> UPowerPowerSource()
                            }

                            @OptIn(LinuxApi::class)
                            val mpvSystem: MpvSystem by lazy {
                                when (DesktopOperatingSystem.current()) {
                                    DesktopOperatingSystem.LINUX -> LinuxMpvSystem
                                }
                            }

                            @OptIn(LinuxApi::class)
                            fun battery(): Int = UPowerPowerSource().percentage()
                        }

                        @OptIn(ExperimentalCoroutinesApi::class, LinuxApi::class)
                        class Screen(private val lock: FreedesktopScreenLock)
                    """.trimIndent(),
                ),
                PlatformSource(
                    "desktop/src/main/kotlin/app/Tray.kt",
                    "@file:OptIn(LinuxApi::class)\n\npackage app\n\nfun tray() = StatusNotifierItem()",
                ),
                PlatformSource(
                    "desktop/src/test/kotlin/app/UPowerPowerSourceTest.kt",
                    "package app\n\n@OptIn(LinuxApi::class)\nclass UPowerPowerSourceTest",
                ),
            ),
            buildFiles = APP_BUILD_FILES + listOf(
                PlatformBuildFile(
                    "features/tray",
                    "kotlin {\n    compilerOptions {\n" +
                        "        optIn.add(\"app.katari.core.common.platform.LinuxApi\")\n" +
                        "    }\n}",
                ),
            ),
            apis = platformApis(),
            exceptions = NO_EXCEPTIONS,
        )

        assertEquals(
            listOf(
                "desktop/src/main/kotlin/app/Tray.kt:1: opts a whole file in to LinuxApi",
                "desktop/src/main/kotlin/app/di/PowerBindings.kt:21: opts in to LinuxApi without a " +
                    "DesktopOperatingSystem.LINUX branch",
                "desktop/src/main/kotlin/app/di/PowerBindings.kt:25: opts a whole class in to LinuxApi",
                "features/tray/build.gradle.kts:3: opts the whole module in to LinuxApi",
            ),
            findings.map { "${it.relativePath}:${it.lineNumber}: ${it.reason.substringBefore(';')}" },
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
            exceptions = NO_EXCEPTIONS,
        )

        assertEquals(
            listOf("feature/src/phoneMain", "feature/src/stray", "phone/src/main"),
            findings.map { it.reason.substringAfter("can't read ").substringBefore(':') },
        )
    }
}
