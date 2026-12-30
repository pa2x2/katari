package app.katari.gradle.extensioncompatibility

import groovy.json.JsonSlurper
import org.gradle.api.GradleException
import java.io.File

/*
 * `app/extension-compatibility.json` lists, per extension family, the extension library versions the app loads. The
 * extension runtime's families are generated from it ([GenerateExtensionFamiliesTask]), README.md's table is rewritten
 * from it ([ReadmeExtensionTable]) and the website reads it, so none of them can state a version the loader doesn't run.
 */

internal data class ExtensionFamily(
    /** Lower case; the generated enum constant is its upper case. */
    val id: String,
    val name: String,
    val library: String,
    /**
     * As the file writes them for people to read: single versions, and consecutive ones as a range (`5.0–5.2`). A version
     * is `major.minor`, or `major` alone for libraries numbered that way. Patch versions are never listed. One that is
     * only out as a pre-release says so (`18-rc1`, `1.7 (pre-release)`) until the app is checked against its release.
     */
    val versionRanges: List<VersionRange>,
    /** Every version in [versionRanges], one by one and without pre-release marks. */
    val versions: List<String>,
)

internal fun readExtensionFamilies(file: File): List<ExtensionFamily> {
    val root = JsonSlurper().parse(file) as? Map<*, *> ?: throw GradleException("${file.name} isn't a JSON object")
    val families = root["families"] as? List<*> ?: throw GradleException("${file.name} has no families list")
    return families.map { entry ->
        val family = entry as? Map<*, *> ?: throw GradleException("${file.name} has a family that isn't an object")
        fun text(key: String): String =
            (family[key] as? String)?.takeIf { it.isNotBlank() }
                ?: throw GradleException("A family in ${file.name} has no $key")
        val id = text("id")
        if (!ID.matches(id)) throw GradleException("Family id '$id' in ${file.name} isn't lower-case letters")
        val ranges = (family["versions"] as? List<*>)?.map { entry ->
            (entry as? String)?.let(VersionRange::parse)
                ?: throw GradleException(
                    "Family '$id' in ${file.name} lists $entry, which isn't major, major.minor, one of them " +
                        "marked as a pre-release, such as 18-rc1 or '1.7 (pre-release)', or a range of them " +
                        "within one major version, such as 5.0–5.2 with an en dash",
                )
        }
        if (ranges.isNullOrEmpty()) throw GradleException("Family '$id' in ${file.name} has no versions")
        ranges.zipWithNext().firstOrNull { (range, next) -> range.isContinuedBy(next) }?.let { (range, next) ->
            throw GradleException("Family '$id' in ${file.name} lists $range and $next, which are one range")
        }
        ExtensionFamily(
            id = id,
            name = text("name"),
            library = text("library"),
            versionRanges = ranges,
            versions = ranges.flatMap { it.versions },
        )
    }.also { list ->
        val duplicate = list.groupBy { it.id }.entries.firstOrNull { it.value.size > 1 }?.key
        if (duplicate != null) throw GradleException("Family id '$duplicate' appears twice in ${file.name}")
    }
}

private val ID = Regex("[a-z]+")
