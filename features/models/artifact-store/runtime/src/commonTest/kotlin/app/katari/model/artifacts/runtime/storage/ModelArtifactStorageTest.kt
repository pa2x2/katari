package app.katari.model.artifacts.runtime.storage

import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.runtime.ConcatenatingPreparer
import app.katari.model.artifacts.runtime.artifactDescriptor
import app.katari.model.artifacts.runtime.artifactFile
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ModelArtifactStorageTest {

    @TempDir
    lateinit var root: File

    private val content = "weights".toByteArray()
    private val descriptor = artifactDescriptor(artifactFile("model.bin", content))

    @Test
    fun `an artifact is installed only after it was committed`() {
        val storage = ModelArtifactStorage(emptySet()) { root }
        storage.begin(descriptor)
        storage.target(descriptor, descriptor.files.single()).writeBytes(content)

        storage.installed(descriptor) shouldBe null
        storage.stored().single().complete shouldBe false

        storage.commit(descriptor)

        storage.installed(descriptor) shouldNotBe null
        storage.stored().single().complete shouldBe true
    }

    @Test
    fun `committing a revision removes the other revisions of the same artifact`() {
        val storage = ModelArtifactStorage(emptySet()) { root }
        val next = artifactDescriptor(artifactFile("model.bin", content), revision = "r2")
        val unrelated = artifactDescriptor(artifactFile("model.bin", content), id = "other.model")
        install(storage, descriptor)
        install(storage, unrelated)

        install(storage, next)

        storage.installed(descriptor) shouldBe null
        storage.stored().map { it.descriptor } shouldContainExactly listOf(unrelated, next)
    }

    @Test
    fun `prepared files written by an older preparer revision are no longer installed`() {
        val preparer = ConcatenatingPreparer(listOf("model.bin"))
        val prepared = artifactDescriptor(artifactFile("model.bin", content), preparation = preparer.preparation)
        val storage = ModelArtifactStorage(setOf(preparer)) { root }
        storage.begin(prepared)
        storage.target(prepared, prepared.files.single()).writeBytes(content)
        storage.prepare(prepared)
        storage.commit(prepared)

        storage.installed(prepared)!!.file("prepared.bin").readBytes() shouldBe content
        storage.target(prepared, prepared.files.single()).exists() shouldBe false

        val updated = ConcatenatingPreparer(listOf("model.bin"), revision = 2)
        ModelArtifactStorage(setOf(updated)) { root }.installed(prepared) shouldBe null
    }

    private fun install(storage: ModelArtifactStorage, descriptor: ModelArtifactDescriptor) {
        storage.begin(descriptor)
        storage.target(descriptor, descriptor.files.single()).writeBytes(content)
        storage.commit(descriptor)
    }
}
