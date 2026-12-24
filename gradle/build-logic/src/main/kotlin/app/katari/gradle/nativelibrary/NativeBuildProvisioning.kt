package app.katari.gradle.nativelibrary

import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters

/**
 * Lets one task at a time in a build provision what native libraries compile with. Several projects need the same zig
 * and CMake, and the file locks that keep other builds away fail rather than wait when taken twice in one process. It
 * holds no state: with a single usage allowed at once, Gradle runs the tasks that use it one after another.
 */
abstract class NativeBuildProvisioning : BuildService<BuildServiceParameters.None>

/** The build's [NativeBuildProvisioning], registered by the first caller. */
internal fun Project.nativeBuildProvisioning(): Provider<NativeBuildProvisioning> =
    gradle.sharedServices.registerIfAbsent("provision-native-build", NativeBuildProvisioning::class.java) {
        maxParallelUsages.set(1)
    }
