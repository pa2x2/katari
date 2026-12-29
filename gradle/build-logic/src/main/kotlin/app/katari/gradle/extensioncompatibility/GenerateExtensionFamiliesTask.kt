package app.katari.gradle.extensioncompatibility

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** Writes the families in [source] as the `ExtensionFamily` enum the extension loader runs by. */
@CacheableTask
abstract class GenerateExtensionFamiliesTask : DefaultTask() {

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val source: RegularFileProperty

    @get:Input
    abstract val packageName: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val sourceFile = source.get().asFile
        val families = readExtensionFamilies(sourceFile)
        val entries = families.joinToString("\n") { family ->
            """
            |    ${family.id.uppercase()}(
            |        library = "${family.library}",
            |        libVersions = ${listOfStrings(family.versions)},
            |        libVersionRanges = ${listOfRanges(family.versionRanges)},
            |    ),
            """.trimMargin()
        }
        val code = """
            |// Generated from ${sourceFile.name} by ${GenerateExtensionFamiliesTask::class.simpleName}; edit that file instead.
            |package ${packageName.get()}
            |
            |/**
            | * The extension families this build loads and the versions of each family's [library] it runs, `major.minor`, or
            | * `major` for libraries numbered that way. [libVersionRanges] is the same list as it is shown to people, with
            | * consecutive versions as a range and pre-releases marked.
            | */
            |enum class ExtensionFamily(
            |    val library: String,
            |    val libVersions: List<String>,
            |    val libVersionRanges: List<LibVersionRange>,
            |) {
            |$entries
            |}
            |
        """.trimMargin()
        val directory = outputDir.get().asFile
        directory.deleteRecursively()
        val file = directory.resolve(packageName.get().replace('.', '/')).resolve("ExtensionFamily.kt")
        file.parentFile.mkdirs()
        file.writeText(code)
    }

    private fun listOfStrings(values: List<String>): String = values.joinToString(prefix = "listOf(", postfix = ")") {
        "\"$it\""
    }

    private fun listOfRanges(ranges: List<VersionRange>): String = ranges.joinToString(
        prefix = "listOf(",
        postfix = ")",
    ) {
        "LibVersionRange(\"${it.untranslatedText}\", isUnnamedPreRelease = ${it.isUnnamedPreRelease})"
    }
}
