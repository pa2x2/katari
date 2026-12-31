package app.katari.gradle.androidsdk

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.gradle.process.ExecOperations
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import javax.inject.Inject

/** Installs the missing [packages] with the SDK's sdkmanager; [lock] keeps builds of other worktrees from racing it. */
@UntrackedTask(because = "Its output is the Android SDK, shared by every build on the machine")
abstract class ProvisionAndroidSdkPackagesTask : DefaultTask() {

    /** sdkmanager's package paths, such as `ndk;30.0.16248370`. */
    @get:Input
    abstract val packages: ListProperty<String>

    @get:Internal
    abstract val sdkDirectory: DirectoryProperty

    @get:Internal
    abstract val lock: RegularFileProperty

    @get:Internal
    abstract val offline: Property<Boolean>

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun provision() {
        val sdk = sdkDirectory.get().asFile
        val lockFile = lock.get().asFile.also { it.parentFile.mkdirs() }
        FileChannel.open(lockFile.toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
            channel.lock().use {
                val missing = packages.get().filterNot {
                    sdk.resolve(it.replace(';', '/')).resolve("source.properties").isFile
                }
                if (missing.isEmpty()) return
                if (offline.get()) {
                    throw GradleException("The Android SDK lacks ${missing.joinToString()} and Gradle runs offline")
                }
                val sdkmanager = sdk.resolve("cmdline-tools/latest/bin/sdkmanager")
                if (!sdkmanager.canExecute()) {
                    throw GradleException(
                        "The Android SDK at $sdk lacks ${missing.joinToString()} and its command-line tools, which " +
                            "would install them. Install the packages with Android Studio's SDK Manager.",
                    )
                }
                execOperations.exec { commandLine(listOf(sdkmanager.absolutePath, "--install") + missing) }
            }
        }
    }
}
