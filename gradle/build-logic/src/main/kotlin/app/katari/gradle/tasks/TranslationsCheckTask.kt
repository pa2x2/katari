package app.katari.gradle.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** Fails on what is wrong in a translation whatever it says. [TranslationsCompleteCheckTask] looks for missing ones. */
abstract class TranslationsCheckTask : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val stringFiles: ConfigurableFileCollection

    @TaskAction
    fun check() {
        val resources = StringResources(stringFiles.files)
        val findings = resources.translations.flatMap { (locale, texts) ->
            // Which quantities a language has isn't known here, only that all its plurals have the same
            val quantities = texts.values.filter { it.forms.size > 1 }.flatMapTo(sortedSetOf()) { it.forms.keys }
            texts.values.flatMap { translation ->
                val english = resources.base[translation.key]
                val problems = if (english == null) {
                    listOf("English doesn't have it; remove it, or move it to the key that replaced it")
                } else {
                    problemsOf(translation, english, quantities)
                }
                problems.map { "$locale ${translation.key}: $it" }
            }
        }
        if (findings.isNotEmpty()) {
            throw GradleException("Translations are wrong:\n" + findings.joinToString("\n") { "  $it" })
        }
    }

    private fun problemsOf(translation: StringResource, english: StringResource, quantities: Set<String>) = buildList {
        val missing = if (translation.forms.keys == setOf(OTHER)) emptySet() else quantities - translation.forms.keys
        if (missing.isNotEmpty()) add("has no form for ${missing.joinToString()}")
        for ((quantity, text) in translation.forms) {
            // Where the English for one names no number, such as "Yesterday", the translation needn't either
            val allowed = listOfNotNull(english.forms[OTHER], english.forms[quantity]).map(::partsOf)
            if (partsOf(text) !in
                allowed
            ) {
                add("needs ${allowed.first()} as the English has, but has ${partsOf(text)}: $text")
            }
        }
    }

    private fun partsOf(text: String): List<String> = partPattern.findAll(text).map { it.value }.sorted().toList()

    private companion object {
        val partPattern = """%(?:\d+\$)?\d*(?:\.\d+)?[a-zA-Z]|%%|\\n""".toRegex()
    }
}
