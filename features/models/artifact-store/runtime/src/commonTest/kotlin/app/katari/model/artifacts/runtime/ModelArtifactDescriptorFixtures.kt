package app.katari.model.artifacts.runtime

import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.descriptor.ModelArtifactFile
import app.katari.model.artifacts.api.descriptor.ModelArtifactHosting
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.api.descriptor.ModelArtifactLicense
import app.katari.model.artifacts.api.descriptor.ModelArtifactPreparation
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.io.File
import java.security.MessageDigest

internal fun artifactFile(name: String, content: ByteArray): ModelArtifactFile = ModelArtifactFile(
    name = name,
    url = "https://models.example/$name",
    sizeBytes = content.size.toLong(),
    sha256 = MessageDigest.getInstance("SHA-256").digest(content).joinToString("") { "%02x".format(it) },
)

internal fun artifactDescriptor(
    vararg files: ModelArtifactFile,
    id: String = "example.model",
    revision: String = "r1",
    preparation: ModelArtifactPreparation? = null,
): ModelArtifactDescriptor = ModelArtifactDescriptor(
    id = ModelArtifactId(id),
    revision = revision,
    displayName = "Example model",
    files = files.toList(),
    license = ModelArtifactLicense("Apache-2.0", "https://license.example"),
    hosting = ModelArtifactHosting.Upstream("https://models.example"),
    preparation = preparation,
)

/** Writes each output as the concatenated downloads, after failing the first [failures] runs. */
internal class ConcatenatingPreparer(
    private val downloads: List<String>,
    override val revision: Int = 1,
    private var failures: Int = 0,
) : ModelArtifactPreparer {
    override val id: String = "concatenating"

    val preparation: ModelArtifactPreparation
        get() = ModelArtifactPreparation(id, listOf("prepared.bin"))

    override fun prepare(download: (name: String) -> File, output: (name: String) -> File) {
        if (failures > 0) {
            failures--
            throw IllegalArgumentException("Unsupported model")
        }
        output("prepared.bin").writeBytes(downloads.map { download(it).readBytes() }.reduce(ByteArray::plus))
    }
}

/** Routes the HTTPS artifact URLs declared by fixtures to a local plain-HTTP test server. */
internal fun MockWebServer.artifactHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .addInterceptor { chain ->
        val original = chain.request().url
        val local = url(original.encodedPath).toString().toHttpUrl()
        chain.proceed(chain.request().newBuilder().url(local).build())
    }
    .build()
