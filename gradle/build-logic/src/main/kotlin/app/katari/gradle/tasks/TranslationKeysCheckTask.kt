package app.katari.gradle.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** Fails when a translation has a key its source set's English no longer has, so translations die with their string. */
abstract class TranslationKeysCheckTask : DefaultTask() {

    @get:Internal
    abstract val repositoryRoot: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val stringFiles: ConfigurableFileCollection

    @TaskAction
    fun check() {
        val root = repositoryRoot.get().asFile
        val files = stringFiles.files.map(::StringResourceFile)
        val baseKeys = files.baseKeys()
        val findings = files.filterNot { it.isBase }.flatMap { translation ->
            val base = baseKeys[translation.resourcesDirectory].orEmpty()
            translation.keys.filterNot(base::contains)
                .map { "${translation.file.relativeTo(root).invariantSeparatorsPath}: $it" }
        }
        if (findings.isNotEmpty()) {
            throw GradleException(
                "Translations have keys their English base doesn't; remove them, or move them to the key that " +
                    "replaced theirs if its English means the same:\n" +
                    findings.sorted().joinToString("\n") { "  $it" },
            )
        }
    }
}
