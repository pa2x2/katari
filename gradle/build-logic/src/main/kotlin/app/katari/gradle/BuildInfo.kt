package app.katari.gradle

import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.logging.Logging
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Instant

private val logger = Logging.getLogger("app.katari.gradle.BuildInfo")

/**
 * The app's `versionName`, read from `app/build.gradle.kts`, where the release workflow also reads it, so the desktop
 * build reports the same version without a second copy of it.
 */
fun Project.getAppVersionName(): Provider<String> {
    val buildFile = layout.settingsDirectory.file("app/build.gradle.kts")
    return providers.fileContents(buildFile).asText.map { script ->
        val versionName = Regex("""^ *versionName = "(.*)"$""", RegexOption.MULTILINE).find(script)?.groupValues?.get(1)
        checkNotNull(versionName) { "${buildFile.asFile} has no versionName = \"…\" line" }
    }
}

/** The app's `versionCode`, read from `app/build.gradle.kts` as [getAppVersionName] reads its name. */
fun Project.getAppVersionCode(): Provider<Int> {
    val buildFile = layout.settingsDirectory.file("app/build.gradle.kts")
    return providers.fileContents(buildFile).asText.map { script ->
        val versionCode = Regex("""^ *versionCode = (\d+)$""", RegexOption.MULTILINE).find(script)?.groupValues?.get(1)
        checkNotNull(versionCode) { "${buildFile.asFile} has no versionCode = … line" }.toInt()
    }
}

/** Whether a release of [versionName] is a pre-release, which the app calls a nightly and which has an icon of its own. */
fun isNightlyVersion(versionName: String): Boolean = '-' in versionName

fun Project.getLatestCommitCount(): Provider<String> {
    return git("rev-list", "--count", "HEAD", default = provider { "0" }).map { it.first }
}

fun Project.getLatestCommitSha(): Provider<String> {
    return git("rev-parse", "--short", "HEAD", default = provider { "unknown" }).map { it.first }
}

fun Project.getLatestCommitTime(): Provider<String> {
    return git("log", "-1", "--format=%ct", default = getCurrentTime()).map { (value, isDefault) ->
        if (isDefault) value else Instant.fromEpochSeconds(value.toLong()).toString()
    }
}

fun Project.getCurrentTime(): Provider<String> {
    return providers.of(CurrentTimeValueSource::class.java) {}
}

private fun Project.git(vararg command: String, default: Provider<String>): Provider<Pair<String, Boolean>> {
    val workTree = layout.settingsDirectory
    return providers.of(GitValueSource::class.java) {
        parameters.command.set(listOf("git", *command))
        parameters.workTree.set(workTree)
        parameters.default.set(default)
    }
}

private abstract class GitValueSource : ValueSource<Pair<String, Boolean>, GitValueSource.Parameters> {

    interface Parameters : ValueSourceParameters {
        val command: ListProperty<String>
        val workTree: DirectoryProperty
        val default: Property<String>
    }

    @get:Inject
    abstract val execOperations: ExecOperations

    override fun obtain(): Pair<String, Boolean> {
        val command = parameters.command.get()
        val output = ByteArrayOutputStream()
        val error = ByteArrayOutputStream()

        val reason = try {
            val result = execOperations.exec {
                commandLine = command
                workingDir = parameters.workTree.get().asFile
                standardOutput = output
                errorOutput = error
                isIgnoreExitValue = true
            }
            if (result.exitValue == 0) return output.toString().trim() to false
            error.toString().trim().ifEmpty { "exited with code ${result.exitValue}" }
        } catch (e: Exception) {
            e.message?.trim().orEmpty().ifEmpty { e.toString() }
        }

        val default = parameters.default.get()
        logger.warn("`${command.joinToString(" ")}` failed, defaulting to \"$default\": $reason")
        return default to true
    }
}

private abstract class CurrentTimeValueSource : ValueSource<String, ValueSourceParameters.None> {

    override fun obtain(): String {
        val now = Clock.System.now()
        return (now - now.nanosecondsOfSecond.nanoseconds).toString()
    }
}
