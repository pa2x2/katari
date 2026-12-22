package app.katari.tools.uikitgallery.capture

import java.io.File

internal fun String.storyPrefixes(): List<String> = split(',').filter(String::isNotBlank)

/** The captures in this folder of the stories whose id starts with one of [prefixes], or of all when there are none. */
internal fun File.pictures(prefixes: List<String>): List<File> = listFiles().orEmpty().filter { file ->
    file.extension == "png" && (prefixes.isEmpty() || prefixes.any(file.name::startsWith))
}
