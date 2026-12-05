package app.katari.gradle.jetbrainsruntime

import app.katari.gradle.chromium.JcefRelease
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.util.zip.ZipFile

/**
 * Fails when the JCEF API this module compiles against isn't the one the pinned JetBrains Runtime carries, which would
 * let code compile against calls the runtime doesn't have. JetBrains publishes the API for a JCEF build only now and
 * then, so the API may come from an earlier build of the same JCEF: the check compares their [JcefApiRelease]s.
 */
abstract class JcefApiVersionCheckTask : DefaultTask() {

    /** The runtime's `release` file, whose `JCEF_VERSION_DETAILED` names the JCEF it carries. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val runtimeRelease: RegularFileProperty

    /** The JCEF API jar, whose `com/jetbrains/cef/version.info` names the JCEF it was built from. */
    @get:Classpath
    abstract val api: ConfigurableFileCollection

    @TaskAction
    fun check() {
        val runtime = JcefRelease(runtimeRelease.get().asFile).detailedVersion
        val apiVersion = api.files.firstNotNullOfOrNull(::versionInfo)
            ?: throw GradleException("No JCEF API jar with $VERSION_INFO among ${api.files}")
        if (apiRelease(runtime) != apiRelease(apiVersion)) {
            throw GradleException(
                "The JetBrains Runtime carries JCEF $runtime, but the JCEF API in gradle/libs.versions.toml is " +
                    "$apiVersion. Pin the API JetBrains publishes for the runtime's JCEF, or a runtime with the API's.",
            )
        }
    }

    private fun versionInfo(jar: File): String? = ZipFile(jar).use { zip ->
        zip.getEntry(VERSION_INFO)?.let { entry -> zip.getInputStream(entry).bufferedReader().use { it.readLine() } }
    }?.trim()

    private fun apiRelease(version: String): String = JcefApiRelease.of(version)?.release
        ?: throw GradleException("Can't read the JCEF version $version")

    private companion object {
        const val VERSION_INFO = "com/jetbrains/cef/version.info"
    }
}
