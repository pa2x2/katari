package app.katari.gradle.nativelibrary

import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import java.io.File

@CacheableTask
abstract class BuildLinuxLibraryTask : BuildNativeLibraryTask() {

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val zigArchive: RegularFileProperty

    @get:Input
    abstract val glibcFloor: Property<String>

    /**
     * The include folder of the JDK running Gradle, for a library that uses JNI; left out of the cache key, as JNI's
     * headers don't change.
     */
    @get:Internal
    abstract val jniHeaders: DirectoryProperty

    // JNA's folder for x86_64 Linux, where the desktop app extracts the library from.
    override fun libraryFolder(): String = "linux-x86-64"

    override fun environment(work: File): Map<String, String> = mapOf(
        "ZIG_GLOBAL_CACHE_DIR" to work.resolve("zig-cache").absolutePath,
        "ZIG_LOCAL_CACHE_DIR" to work.resolve("zig-cache").absolutePath,
    )

    override fun toolchainArguments(work: File): List<String> {
        val zig = unpack(zigArchive.get().asFile, work.resolve("zig"))
        val target = "x86_64-linux-gnu.${glibcFloor.get()}"
        val toolchain = work.resolve("toolchain").apply { mkdirs() }
        // zig emits debug info unless told not to, and with it clang 22 needs over 10 GB for glslang's
        // SPIRV/doc.cpp. -g0 comes before the build's own flags, so a build that asks for -g still gets it.
        val wrappers = mapOf(
            "cc" to "cc -target $target -g0",
            "c++" to "c++ -target $target -g0",
            "ar" to "ar",
            "ranlib" to "ranlib",
        ).mapValues { (name, command) ->
            toolchain.resolve(name).apply {
                writeText("#!/bin/sh\nexec \"${zig.resolve("zig").absolutePath}\" $command \"\$@\"\n")
                setExecutable(true)
            }
        }
        val toolchainFile = toolchain.resolve("toolchain.cmake").apply {
            writeText(
                """
                set(CMAKE_SYSTEM_NAME Linux)
                set(CMAKE_SYSTEM_PROCESSOR x86_64)
                set(CMAKE_C_COMPILER ${wrappers.getValue("cc").absolutePath})
                set(CMAKE_CXX_COMPILER ${wrappers.getValue("c++").absolutePath})
                set(CMAKE_AR ${wrappers.getValue("ar").absolutePath})
                set(CMAKE_RANLIB ${wrappers.getValue("ranlib").absolutePath})
                # CMake finds headers and libraries in zig's glibc and where the project adds, never this machine's.
                list(APPEND CMAKE_FIND_ROOT_PATH ${zig.resolve("lib/libc").absolutePath})
                set(CMAKE_SYSTEM_INCLUDE_PATH /include/generic-glibc)
                set(CMAKE_FIND_ROOT_PATH_MODE_PROGRAM NEVER)
                set(CMAKE_FIND_ROOT_PATH_MODE_LIBRARY ONLY)
                set(CMAKE_FIND_ROOT_PATH_MODE_INCLUDE ONLY)
                set(CMAKE_FIND_ROOT_PATH_MODE_PACKAGE ONLY)
                """.trimIndent(),
            )
        }
        val jniArguments = jniHeaders.orNull?.let { listOf("-DJNI_INCLUDE_DIR=${it.asFile.absolutePath}") }.orEmpty()
        return listOf("--toolchain", toolchainFile.absolutePath) + jniArguments
    }
}
