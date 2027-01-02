package app.katari.gradle.platformparity

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** Writes [PlatformApis]: what each platform's code can name from outside the repository. */
@CacheableTask
abstract class PlatformApiIndexTask : DefaultTask() {

    /** What each app's `indexPlatformApiLibraries` wrote, in a file called after its platform. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val platformNames: ConfigurableFileCollection

    @get:Classpath
    abstract val androidStandIns: ConfigurableFileCollection

    @get:OutputFile
    abstract val index: RegularFileProperty

    @TaskAction
    fun action() {
        PlatformApis(
            platforms = platformNames.files.associate { file ->
                Platform(file.nameWithoutExtension) to PlatformApiNames.read(file.readLines())
            },
            androidStandIns = indexClasspath(androidStandIns),
        ).write(index.get().asFile)
    }
}
