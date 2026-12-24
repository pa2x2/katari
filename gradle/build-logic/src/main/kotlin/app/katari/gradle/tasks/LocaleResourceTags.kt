package app.katari.gradle.tasks

import java.io.File
import kotlin.math.ceil

/**
 * The language tags of the languages i18n has strings in, sorted, from its string files: one per resource folder that
 * isn't empty, `base` being English and Android's `-r` and `b+` qualifiers written as tags. Android's
 * `locales_config.xml` ([GenerateLocalesConfigTask]) and the app's language list ([GenerateAppLocaleTagsTask]) both
 * list these, so the app offers the languages Android knows it has.
 */
internal fun localeResourceTags(localeFiles: Iterable<File>): List<String> = localeFiles.asSequence()
    .filterNot { it.readText().contains(emptyResourcesElement) }
    .map {
        it.parentFile.name
            .replace("base", "en")
            .replace("-r", "-")
            .replace("+", "-")
    }
    .distinct()
    .sorted()
    .toList()

/**
 * How many of the base texts the most translated language has, in percent and rounded up, so that "at most" this much
 * holds for every language.
 */
internal fun mostTranslatedPercent(localeFiles: Iterable<File>): Int {
    val keysByLocale = localeFiles.groupBy { it.parentFile.name }
        .mapValues { (_, files) ->
            files.flatMapTo(mutableSetOf()) { file ->
                translatableText.findAll(file.readText()).map { it.groupValues[1] }
            }
        }
    val base = keysByLocale.getValue("base")
    val mostTranslated = (keysByLocale - "base").values.maxOf { keys -> keys.count(base::contains) }
    return ceil(mostTranslated * 100.0 / base.size).toInt()
}

private val translatableText = "<(?:string|plurals) name=\"([^\"]+)\"(?! translatable=\"false\")".toRegex()

private val emptyResourcesElement = "<resources>\\s*</resources>|<resources\\s*/>".toRegex()
