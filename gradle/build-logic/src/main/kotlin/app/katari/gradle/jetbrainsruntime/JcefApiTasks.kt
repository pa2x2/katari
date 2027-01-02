package app.katari.gradle.jetbrainsruntime

import app.katari.gradle.configurations.VERIFY_TESTS_TASK_NAME
import app.katari.gradle.desktop.DesktopSystem
import app.katari.gradle.javaruntime.provisionJavaRuntime
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.kotlin.dsl.register

/**
 * Keeps this module's compile-time JCEF API on the JCEF the pinned JetBrains Runtime carries: registers
 * `checkJcefApiVersion`, run by `verifyTests`, the check every change passes before it is committed, and
 * `updateJcefApi`, which moves the API after the runtime.
 */
fun Project.jcefApiFollowsJetBrainsRuntime() {
    // Every system's runtime carries the same JCEF, so any tells its version
    val runtime = jetBrainsRuntime(DesktopSystem.current ?: DesktopSystem.entries.first())
    val provision = provisionJavaRuntime(runtime.pinned)
    val api = configurations.named("compileClasspath").map { classpath ->
        classpath.incoming.artifactView {
            componentFilter { it is ModuleComponentIdentifier && it.group == JCEF_GROUP }
        }.files
    }
    val check = tasks.register<JcefApiVersionCheckTask>("checkJcefApiVersion") {
        description = "Checks that the JCEF API compiled against is the one the JetBrains Runtime carries."
        group = "verification"
        dependsOn(provision)
        runtimeRelease.set(runtime.release)
        this.api.from(api)
    }
    tasks.named(VERIFY_TESTS_TASK_NAME) { dependsOn(check) }
    tasks.register<UpdateJcefApiTask>("updateJcefApi") {
        description = "Pins the JCEF API JetBrains publishes for the JCEF the JetBrains Runtime carries."
        dependsOn(provision)
        runtimeRelease.set(runtime.release)
        catalog.set(layout.settingsDirectory.file("gradle/libs.versions.toml"))
        verificationMetadata.set(layout.settingsDirectory.file("gradle/verification-metadata.xml"))
    }
}

internal const val JCEF_GROUP = "org.jetbrains.intellij.deps.jcef"
