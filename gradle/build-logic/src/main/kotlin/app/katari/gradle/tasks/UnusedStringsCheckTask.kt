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

/** Fails when an English string is referenced nowhere, so a string goes when the last code showing it does. */
abstract class UnusedStringsCheckTask : DefaultTask() {

    @get:Internal
    abstract val repositoryRoot: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val stringFiles: ConfigurableFileCollection

    /** The Kotlin and XML files that can name a string. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @TaskAction
    fun check() {
        val root = repositoryRoot.get().asFile
        val referenced = sources.files.flatMapTo(mutableSetOf()) { source ->
            referencePattern.findAll(source.readText()).map { it.groupValues[1] }
        }
        val findings = stringFiles.files.map(::StringResourceFile).filter { it.isBase }.flatMap { base ->
            // moko names the accessor of a dotted key with underscores
            base.texts.map { it.key.name }.filterNot { it.replace('.', '_') in referenced }
                .map { "${base.file.relativeTo(root).invariantSeparatorsPath}: $it" }
        }
        if (findings.isNotEmpty()) {
            throw GradleException(
                "English strings that nothing references; remove each from base and every translation:\n" +
                    findings.sorted().joinToString("\n") { "  $it" },
            )
        }
    }

    private companion object {
        val referencePattern =
            """(?:\b(?:MR\.(?:strings|plurals)|PlatformStrings|PlatformPlurals|R\.string|R\.plurals)\.|@string/|@plurals/)(\w+)"""
                .toRegex()
    }
}
