package app.katari.gradle.tasks

import java.io.File

/** Writes [code] as the file [name] of the package [packageName] in this source root. */
internal fun File.writeKotlinSource(packageName: String, name: String, code: String) {
    val file = resolve(packageName.replace('.', '/')).resolve("$name.kt")
    file.parentFile.mkdirs()
    file.writeText(code)
}

internal fun String.toKotlinStringLiteral(): String {
    val escaped = replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
    return "\"$escaped\""
}
