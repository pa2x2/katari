package app.katari.gradle.ncnn

import app.katari.gradle.androidsdk.ProvisionAndroidSdkPackagesTask
import app.katari.gradle.download.PinnedFile
import app.katari.gradle.download.ProvisionPinnedFilesTask
import app.katari.gradle.extensions.katari
import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register

internal class NcnnBuildTools(
    val source: PinnedFile,
    val zig: PinnedFile,
    val ndkVersion: String,
    val cmakeVersion: String,
    val glibcFloor: String,
)

internal fun Project.ncnnBuildTools(): NcnnBuildTools {
    val cache = gradle.gradleUserHomeDir.resolve("caches/katari")
    val ncnn = katari.versions.ncnn.asProvider().get()
    val zig = katari.versions.zig.asProvider().get()
    return NcnnBuildTools(
        source = PinnedFile(
            name = "the ncnn source",
            url = "https://github.com/Tencent/ncnn/releases/download/$ncnn/ncnn-$ncnn-full-source.zip",
            sha256 = katari.versions.ncnn.sha256.get(),
            file = cache.resolve("ncnn/ncnn-$ncnn-full-source.zip"),
        ),
        zig = PinnedFile(
            name = "zig",
            url = "https://ziglang.org/download/$zig/zig-x86_64-linux-$zig.tar.xz",
            sha256 = katari.versions.zig.linux.x64.sha256.get(),
            file = cache.resolve("zig/zig-x86_64-linux-$zig.tar.xz"),
        ),
        ndkVersion = katari.versions.android.ndk.get(),
        cmakeVersion = katari.versions.android.cmake.get(),
        glibcFloor = katari.versions.desktop.glibc.floor.get(),
    )
}

internal fun Project.provisionNcnnBuildFiles(tools: NcnnBuildTools): TaskProvider<ProvisionPinnedFilesTask> {
    val offline = gradle.startParameter.isOffline
    return tasks.register<ProvisionPinnedFilesTask>("provisionNcnnBuildFiles") {
        description = "Downloads and verifies the ncnn source and zig."
        files.set(listOf(tools.source, tools.zig))
        this.offline.set(offline)
    }
}

internal fun Project.provisionNcnnSdkPackages(
    tools: NcnnBuildTools,
    sdkDirectory: Provider<Directory>,
): TaskProvider<ProvisionAndroidSdkPackagesTask> {
    val offline = gradle.startParameter.isOffline
    val lock = gradle.gradleUserHomeDir.resolve("caches/katari/android-sdk.lock")
    return tasks.register<ProvisionAndroidSdkPackagesTask>("provisionNcnnSdkPackages") {
        description = "Installs the NDK and CMake the ncnn library compiles with."
        packages.set(listOf("ndk;${tools.ndkVersion}", "cmake;${tools.cmakeVersion}"))
        this.sdkDirectory.set(sdkDirectory)
        this.lock.set(lock)
        this.offline.set(offline)
    }
}
