package app.katari.gradle.jetbrainsruntime

import app.katari.gradle.desktop.DesktopSystem
import app.katari.gradle.javaruntime.pinnedJavaRuntimeLauncher
import app.katari.gradle.javaruntime.provisionJavaRuntime
import org.gradle.api.Project
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.withType
import org.jetbrains.compose.desktop.application.dsl.JvmApplication
import java.lang.module.ModuleFinder

/**
 * Starts [task] on the pinned JetBrains Runtime, made ready first, through the launcher Gradle's `JavaExec` lets a
 * build pick; with `-PsystemJdk`, or on a system the app isn't built for, it stays on the JDK running Gradle.
 */
fun Project.launchOnJetBrainsRuntime(task: TaskProvider<out JavaExec>) {
    val system = DesktopSystem.current
    if (runsOnSystemJdk || system == null) return
    val runtime = jetBrainsRuntime(system).pinned
    val provision = provisionJavaRuntime(runtime)
    val launcher = pinnedJavaRuntimeLauncher(runtime)
    task.configure {
        dependsOn(provision)
        javaLauncher.set(launcher)
    }
}

/**
 * Starts [application]'s run tasks on the pinned JetBrains Runtime: Compose's `javaHome` makes it each run task's
 * executable, and the task's launcher, which Gradle starts the task with, is the same runtime. With `-PsystemJdk`, or
 * on a system the app isn't built for, they stay on the JDK running Gradle, Compose's default. Compose's packaging
 * tasks read `javaHome` too and need a full JDK, which this runtime isn't, so the app is packaged without them.
 */
internal fun Project.runOnJetBrainsRuntime(application: JvmApplication) {
    val system = DesktopSystem.current
    if (runsOnSystemJdk || system == null) {
        // Gradle may run on a JetBrains Runtime too; other JDKs lack the module the options name
        if (ModuleFinder.ofSystem().find("jcef").isPresent) application.jvmArgs += JCEF_JVM_OPTIONS
        return
    }
    val runtime = jetBrainsRuntime(system).pinned
    val provision = provisionJavaRuntime(runtime)
    application.javaHome = runtime.home.absolutePath
    application.jvmArgs += JCEF_JVM_OPTIONS
    val launcher = pinnedJavaRuntimeLauncher(runtime)
    tasks.withType<JavaExec>().configureEach {
        dependsOn(provision)
        javaLauncher.set(launcher)
    }
}

/** What the app's JVM grants the runtime's JCEF, and the app of it. */
internal val JCEF_JVM_OPTIONS = listOf(
    // Lets it load Chromium: it is a module of the runtime, so the app's own grant to the class path doesn't cover it
    "--enable-native-access=jcef",
    // The browser's own class, whose DevTools calls the app matches with their answers (JcefDevToolsSession)
    "--add-exports=jcef/com.jetbrains.cef.remote.browser=ALL-UNNAMED",
)
