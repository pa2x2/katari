package app.katari.gradle.nativelibrary

import app.katari.gradle.androidsdk.ProvisionAndroidSdkPackagesTask
import app.katari.gradle.download.PinnedFile
import app.katari.gradle.download.ProvisionPinnedFilesTask
import app.katari.gradle.extensions.katari
import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register

/** What native libraries compile with, pinned in `gradle/katari.versions.toml`. */
internal class NativeBuildTools(
    val zig: PinnedFile,
    val ndkVersion: String,
    val cmakeVersion: String,
    val glibcFloor: String,
)

internal fun Project.nativeBuildTools(): NativeBuildTools {
    val zig = katari.versions.zig.asProvider().get()
    return NativeBuildTools(
        zig = PinnedFile(
            name = "zig",
            url = "https://ziglang.org/download/$zig/zig-x86_64-linux-$zig.tar.xz",
            sha256 = katari.versions.zig.linux.x64.sha256.get(),
            file = nativeBuildCache.resolve("zig/zig-x86_64-linux-$zig.tar.xz"),
        ),
        ndkVersion = katari.versions.android.ndk.get(),
        cmakeVersion = katari.versions.android.cmake.get(),
        glibcFloor = katari.versions.desktop.glibc.floor.get(),
    )
}

/** Where the files native libraries build from are downloaded, once per machine. */
internal val Project.nativeBuildCache get() = gradle.gradleUserHomeDir.resolve("caches/katari")

/** Registers this project's task that makes zig and [sources] ready. */
internal fun Project.provisionNativeBuildFiles(
    tools: NativeBuildTools,
    sources: List<SourceArchive>,
): TaskProvider<ProvisionPinnedFilesTask> {
    val offline = gradle.startParameter.isOffline
    val provisioning = nativeBuildProvisioning()
    return tasks.register<ProvisionPinnedFilesTask>("provisionNativeBuildFiles") {
        description = "Downloads and verifies zig and what the project's native library builds from."
        usesService(provisioning)
        files.set(sources.map { it.pinned } + tools.zig)
        this.offline.set(offline)
    }
}

/** Registers this project's task that installs [packages], named as sdkmanager names them. */
internal fun Project.provisionNativeSdkPackages(
    packages: List<String>,
    sdkDirectory: Provider<Directory>,
): TaskProvider<ProvisionAndroidSdkPackagesTask> {
    val offline = gradle.startParameter.isOffline
    val provisioning = nativeBuildProvisioning()
    val lock = nativeBuildCache.resolve("android-sdk.lock")
    return tasks.register<ProvisionAndroidSdkPackagesTask>("provisionNativeSdkPackages") {
        description = "Installs the Android SDK packages the project's native library compiles with."
        usesService(provisioning)
        this.packages.set(packages)
        this.sdkDirectory.set(sdkDirectory)
        this.lock.set(lock)
        this.offline.set(offline)
    }
}
