package app.katari.gradle.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.options.Option
import org.gradle.work.DisableCachingByDefault

/** Takes the texts by name, so that recording a few never passes off others as compared. */
@DisableCachingByDefault(because = "Updates its own output")
abstract class RecordTranslationsTask : DefaultTask() {

    @get:Input
    @get:Option(option = "keys", description = "The compared texts' names, separated by commas.")
    abstract val keys: Property<String>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val stringFiles: ConfigurableFileCollection

    @get:OutputFile
    abstract val record: RegularFileProperty

    @TaskAction
    fun record() {
        val base = StringResources(stringFiles.files).base
        val names = keys.get().split(',').map(String::trim).filter(String::isNotEmpty).toSet()
        val compared = base.values.filter { it.key.name in names }
        val unknown = names - compared.mapTo(mutableSetOf()) { it.key.name }
        if (unknown.isNotEmpty()) throw GradleException("English has no ${unknown.joinToString()}")
        TranslationRecord(record.get().asFile).write(base, compared)
    }
}
