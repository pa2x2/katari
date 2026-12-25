package app.katari.gradle.nativelibrary

import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import java.io.File

@CacheableTask
abstract class BuildAndroidLibraryTask : BuildNativeLibraryTask() {

    @get:Input
    abstract val abi: Property<String>

    @get:Input
    abstract val ndkVersion: Property<String>

    @get:Input
    abstract val minSdk: Property<Int>

    override fun libraryFolder(): String = abi.get()

    override fun toolchainArguments(work: File): List<String> {
        val ndk = sdkDirectory.get().asFile.resolve("ndk/${ndkVersion.get()}")
        return listOf(
            "-DCMAKE_TOOLCHAIN_FILE=${ndk.resolve("build/cmake/android.toolchain.cmake").absolutePath}",
            "-DANDROID_ABI=${abi.get()}",
            "-DANDROID_PLATFORM=android-${minSdk.get()}",
            "-DANDROID_STL=c++_static",
        )
    }
}
