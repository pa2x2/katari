package app.katari.gradle.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** Fails while a text isn't translated, or its translations were written for an older English, which a release waits for. */
abstract class TranslationsCompleteCheckTask : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val stringFiles: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val record: RegularFileProperty

    @TaskAction
    fun check() {
        val resources = StringResources(stringFiles.files)
        val record = TranslationRecord(record.get().asFile)
        reportUnknownNames(resources, record)

        val findings = resources.base.values.filter { it.isTranslatable }.flatMap { english ->
            val missing = resources.translations.filterValues { english.key !in it }.keys
            val text = english.forms.getValue(OTHER)
            buildList {
                if (missing.isNotEmpty()) add("not in ${missing.joinToString()}: ${english.key}: $text")
                if (missing.size < resources.translations.size && !record.fits(english)) {
                    add("not compared with its English: ${english.key}: $text")
                }
            }
        }
        if (findings.isNotEmpty()) {
            throw GradleException(
                "${findings.size} translations are missing or may be out of date. The translations skill says how to " +
                    "write and record them:\n" + findings.sorted().joinToString("\n") { "  $it" },
            )
        }
    }

    /**
     * A sentence that sends someone to a button has to call it what the button says. Only listed, as a name can also be
     * another app's or stand in another case, and only until the text is recorded, as someone has looked by then.
     */
    private fun reportUnknownNames(resources: StringResources, record: TranslationRecord) {
        val englishNames = resources.base.names()
        val unknown = resources.translations.flatMap { (locale, texts) ->
            val names = texts.names()
            resources.base.values.filterNot(record::fits).flatMap { english ->
                val quoted = texts[english.key]?.quotedNames().orEmpty()
                val unknown = if (english.quotedNames().all { it in englishNames }) quoted - names else emptySet()
                unknown.map { "$locale ${english.key}: $it" }
            }
        }
        if (unknown.isNotEmpty()) {
            logger.lifecycle(
                "Quoted names that no text of the app has; look whether each is the name the app shows:\n" +
                    unknown.joinToString("\n") { "  $it" },
            )
        }
    }

    private fun Map<StringResourceKey, StringResource>.names(): Set<String> =
        values.flatMapTo(mutableSetOf()) { text -> text.forms.values.map(::comparable) }

    private fun StringResource.quotedNames(): Set<String> = forms.values
        .flatMap { quotedPattern.findAll(it.replace("\\\"", "\"")) }
        .flatMap { it.groupValues[1].split(" › ") }
        .filterNot { '%' in it }
        .mapTo(mutableSetOf(), ::comparable)

    private fun comparable(name: String): String = name.trim().trimEnd('…').lowercase()

    private companion object {
        val quotedPattern = """[«“"]([^«»“”"]+)[»”"]""".toRegex()
    }
}
