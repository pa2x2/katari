package app.katari.gradle.tasks

import java.io.File

/**
 * A moko-resources `strings.xml` or `plurals.xml`: `resources/<locale>/<file>`, where `resources` is a source set's
 * `moko-resources` folder and `base` is the English every locale translates.
 */
internal class StringResourceFile(val file: File) {
    val resourcesDirectory: File = file.parentFile.parentFile
    val isBase: Boolean = file.parentFile.name == BASE_LOCALE
    val keys: List<String> by lazy { keyPattern.findAll(file.readText()).map { it.groupValues[1] }.toList() }
}

/** The keys of each source set's `base` files, by the source set's `moko-resources` folder. */
internal fun Iterable<StringResourceFile>.baseKeys(): Map<File, Set<String>> = filter { it.isBase }
    .groupBy { it.resourcesDirectory }
    .mapValues { (_, files) -> files.flatMapTo(mutableSetOf()) { it.keys } }

private const val BASE_LOCALE = "base"

private val keyPattern = """<(?:string|plurals)\s+name="([^"]+)"""".toRegex()
