package app.katari.gradle.libarchive

import app.katari.gradle.download.PinnedFile
import app.katari.gradle.extensions.katari
import app.katari.gradle.nativelibrary.SourceArchive
import app.katari.gradle.nativelibrary.desktopLibraries
import app.katari.gradle.nativelibrary.nativeBuildCache
import app.katari.gradle.nativelibrary.nativeBuildTools
import app.katari.gradle.nativelibrary.provisionNativeBuildFiles
import app.katari.gradle.nativelibrary.provisionNativeSdkPackages
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType

/** Compiles libarchive with its compression libraries built in for the desktop target; Android's comes as an AAR. */
fun Project.libarchiveLibrary() {
    val tools = nativeBuildTools()
    val sources = libarchiveSources()
    val sdkDirectory = extensions.getByType<KotlinMultiplatformAndroidComponentsExtension>().sdkComponents.sdkDirectory
    val prerequisites = listOf(
        provisionNativeBuildFiles(tools, sources),
        provisionNativeSdkPackages(listOf("cmake;${tools.cmakeVersion}"), sdkDirectory),
    )
    desktopLibraries("buildLibarchive", tools, { sources }, sdkDirectory, prerequisites) {
        description = "Compiles libarchive for ${target.get().libraryBuild}."
    }
}

private fun Project.libarchiveSources(): List<SourceArchive> {
    val libarchive = katari.versions.libarchive.asProvider().get()
    val zlib = katari.versions.zlib.asProvider().get()
    val bzip2 = katari.versions.bzip2.asProvider().get()
    val xz = katari.versions.xz.asProvider().get()
    val zstd = katari.versions.zstd.asProvider().get()
    val lz4 = katari.versions.lz4.asProvider().get()
    val github = "https://github.com"
    // .github/renovate/pin-checksums.sh downloads these from the same addresses.
    return listOf(
        source(
            "libarchive",
            "$github/libarchive/libarchive/releases/download/v$libarchive/libarchive-$libarchive.tar.xz",
            katari.versions.libarchive.sha256.get(),
        ),
        source(
            "zlib",
            "$github/madler/zlib/releases/download/v$zlib/zlib-$zlib.tar.xz",
            katari.versions.zlib.sha256.get(),
        ),
        source(
            "bzip2",
            "https://sourceware.org/pub/bzip2/bzip2-$bzip2.tar.gz",
            katari.versions.bzip2.sha256.get(),
        ),
        source(
            "xz",
            "$github/tukaani-project/xz/releases/download/v$xz/xz-$xz.tar.xz",
            katari.versions.xz.sha256.get(),
        ),
        source(
            "zstd",
            "$github/facebook/zstd/releases/download/v$zstd/zstd-$zstd.tar.gz",
            katari.versions.zstd.sha256.get(),
        ),
        source(
            "lz4",
            "$github/lz4/lz4/releases/download/v$lz4/lz4-$lz4.tar.gz",
            katari.versions.lz4.sha256.get(),
        ),
    )
}

private fun Project.source(name: String, url: String, sha256: String) = SourceArchive(
    cmakeVariable = "${name.uppercase()}_SOURCE_DIR",
    pinned = PinnedFile(
        name = "the $name source",
        url = url,
        sha256 = sha256,
        file = nativeBuildCache.resolve("libarchive/${url.substringAfterLast('/')}"),
    ),
)
