package app.katari.gradle.platformparity

import java.io.File

/**
 * The code that broke a rule before the rule existed, one [PlatformFinding.subject] per line of a file
 * beside the checks. A line that no finding needs is reported, so the list only gets shorter; what is new is fixed
 * rather than added to it.
 */
internal data class PlatformExceptions(val relativePath: String, val content: String) {

    fun apply(findings: List<PlatformFinding>): List<PlatformFinding> {
        val lineNumbers = content.lines()
            .mapIndexed { index, line -> line.trim() to index + 1 }
            .filter { (line, _) -> line.isNotEmpty() && !line.startsWith("#") }
            .toMap()
        val settled = lineNumbers.keys - findings.mapNotNull { it.subject }.toSet()
        return findings.filter { it.subject !in lineNumbers } + settled.map { subject ->
            PlatformFinding(
                relativePath = relativePath,
                lineNumber = lineNumbers.getValue(subject),
                reason = "\"$subject\" no longer holds; remove the line",
            )
        }
    }

    companion object {
        fun read(root: File, file: File) = PlatformExceptions(
            relativePath = file.relativeTo(root).invariantSeparatorsPath,
            content = file.readText(),
        )
    }
}
