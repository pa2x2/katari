package app.katari.gradle.jetbrainsruntime

import app.katari.gradle.chromium.JcefRelease
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

/**
 * Pins the JCEF API to one JetBrains has published for the JCEF the JetBrains Runtime carries, in the version catalog and
 * in Gradle's dependency verification metadata with the SHA-256 sums published beside its files: run after the runtime
 * is upgraded, so that `checkJcefApiVersion` passes again. The API is the newest build on the runtime's branch up to the
 * runtime's own build, which JetBrains may not have published the API for; failing that, the newest build of the same
 * JCEF on any branch.
 */
abstract class UpdateJcefApiTask : DefaultTask() {

    @get:Internal
    abstract val runtimeRelease: RegularFileProperty

    @get:Internal
    abstract val catalog: RegularFileProperty

    @get:Internal
    abstract val verificationMetadata: RegularFileProperty

    @TaskAction
    fun update() {
        val runtime = JcefRelease(runtimeRelease.get().asFile).detailedVersion
        val wanted = JcefApiRelease.of(runtime) ?: throw GradleException("Can't read the JCEF version $runtime")
        val published = VERSION.findAll(fetch("$ARTIFACTS/maven-metadata.xml"))
            .map { it.groupValues[1] }
            .mapNotNull { version ->
                JcefApiRelease.of(version)?.takeIf { it.release == wanted.release }?.let { version to it }
            }
            .toList()
        val version = published
            .filter { (_, api) -> api.branch == wanted.branch && api.build <= wanted.build }
            .ifEmpty { published }
            .maxWithOrNull(compareBy({ it.second.branch }, { it.second.build }))
            ?.first
            ?: throw GradleException("JetBrains has published no JCEF API for the runtime's JCEF $runtime yet")

        val catalogFile = catalog.get().asFile
        catalogFile.writeText(catalogFile.readText().replaceExactlyOnce(CATALOG_ENTRY, "jcef = \"$version\""))

        val artifacts = listOf("jar", "pom").joinToString("") { extension ->
            val name = "jcef-$version.$extension"
            val sha256 = fetch("$ARTIFACTS/$version/$name.sha256").trim().substringBefore(' ')
            """
            |         <artifact name="$name">
            |            <sha256 value="$sha256" origin="intellij-dependencies .sha256"/>
            |         </artifact>
            |
            """.trimMargin()
        }
        val component = """
            |      <component group="$JCEF_GROUP" name="jcef" version="$version">
            |$artifacts      </component>
            |
        """.trimMargin()
        val metadataFile = verificationMetadata.get().asFile
        metadataFile.writeText(metadataFile.readText().replaceExactlyOnce(METADATA_COMPONENT, component))
    }

    private fun fetch(url: String): String {
        val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()
        val response = client.send(HttpRequest.newBuilder(URI(url)).build(), HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() != HTTP_OK) throw GradleException("Can't fetch $url: HTTP ${response.statusCode()}")
        return response.body()
    }

    private fun String.replaceExactlyOnce(pattern: Regex, replacement: String): String {
        val matches = pattern.findAll(this).count()
        if (matches != 1) throw GradleException("Expected one match of $pattern, found $matches")
        return pattern.replace(this) { replacement }
    }

    private companion object {
        // The repository settings.gradle.kts resolves the group from.
        const val ARTIFACTS =
            "https://cache-redirector.jetbrains.com/intellij-dependencies/org/jetbrains/intellij/deps/jcef/jcef"
        const val HTTP_OK = 200

        val VERSION = Regex("<version>([^<]+)</version>")
        val CATALOG_ENTRY = Regex("""^jcef = "[^"]*"""", RegexOption.MULTILINE)
        val METADATA_COMPONENT = Regex(
            """^ *<component group="${Regex.escape(JCEF_GROUP)}" name="jcef" .*?</component>\n""",
            setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL),
        )
    }
}
