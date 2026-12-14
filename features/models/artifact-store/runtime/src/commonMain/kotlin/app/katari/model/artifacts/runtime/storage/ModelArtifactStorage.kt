package app.katari.model.artifacts.runtime.storage

import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.descriptor.ModelArtifactFile
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import app.katari.model.artifacts.api.state.InstalledModelArtifact
import app.katari.model.artifacts.api.state.StoredModelArtifact
import kotlinx.serialization.json.Json
import java.io.File

/**
 * On-disk layout of model artifacts: `<root>/<id>/<revision>/`.
 *
 * A revision directory holds its descriptor from the moment a download starts, the artifact files, and an
 * installation marker that is written only after every file was verified. An artifact with a preparation keeps its
 * prepared files in `prepared/` and drops its downloads once installed; its marker names the preparer revision that
 * wrote them, so a newer preparer makes the install incomplete again. The root is resolved on first access so
 * installing the Feature performs no file-system work.
 */
internal class ModelArtifactStorage(
    preparers: Set<ModelArtifactPreparer>,
    root: () -> File,
) {
    private val root by lazy(root)
    private val preparers = preparers.associateBy(ModelArtifactPreparer::id)
    private val json = Json { ignoreUnknownKeys = true }

    fun installed(descriptor: ModelArtifactDescriptor): InstalledModelArtifact? {
        val directory = revisionDirectory(descriptor)
        val marker = File(directory, INSTALLED_MARKER)
        if (!marker.isFile || marker.readText() != installedStamp(descriptor)) return null
        if (readDescriptor(directory) != descriptor) return null
        val preparation = descriptor.preparation
        val complete = if (preparation == null) {
            descriptor.files.all { downloaded(descriptor, it) }
        } else {
            preparation.outputs.all { File(directory, "$PREPARED_DIRECTORY/$it").isFile }
        }
        val contents = if (preparation == null) directory else File(directory, PREPARED_DIRECTORY)
        return InstalledModelArtifact(descriptor, contents).takeIf { complete }
    }

    /**
     * Prepares the revision directory for a download, discarding stored content of a different descriptor and
     * whatever an earlier, no longer valid installation left.
     */
    fun begin(descriptor: ModelArtifactDescriptor) {
        val directory = revisionDirectory(descriptor)
        if (directory.exists() && readDescriptor(directory) != descriptor) {
            directory.deleteRecursively()
        }
        File(directory, INSTALLED_MARKER).delete()
        File(directory, PREPARED_DIRECTORY).deleteRecursively()
        File(directory, PREPARING_DIRECTORY).deleteRecursively()
        directory.mkdirs()
        check(directory.isDirectory) { "Cannot create model artifact directory ${directory.path}" }
        File(directory, DESCRIPTOR_FILE).writeText(
            json.encodeToString(StoredModelArtifactDescriptor.serializer(), descriptor.toStored()),
        )
    }

    /**
     * Writes the prepared files from the complete downloads. Blocks for as long as the preparer runs, and throws
     * whatever it throws; the downloads stay either way.
     */
    fun prepare(descriptor: ModelArtifactDescriptor) {
        val preparation = checkNotNull(descriptor.preparation)
        val preparer = checkNotNull(preparers[preparation.preparer]) { "No preparer '${preparation.preparer}'" }
        val directory = revisionDirectory(descriptor)
        val work = File(directory, PREPARING_DIRECTORY)
        work.deleteRecursively()
        preparer.prepare(
            download = { name ->
                require(descriptor.files.any { it.name == name }) { "Model artifact has no download '$name'" }
                File(directory, name)
            },
            output = { name ->
                require(name in preparation.outputs) { "Model artifact has no prepared file '$name'" }
                File(work, name).also { it.parentFile?.mkdirs() }
            },
        )
        val missing = preparation.outputs.filterNot { File(work, it).isFile }
        check(missing.isEmpty()) { "Preparer '${preparer.id}' did not write $missing" }
        val prepared = File(directory, PREPARED_DIRECTORY)
        prepared.deleteRecursively()
        check(work.renameTo(prepared)) { "Cannot move ${work.path} into place" }
    }

    /** Whether [file] is in place: the downloader moves a file there only once its size and digest match. */
    fun downloaded(descriptor: ModelArtifactDescriptor, file: ModelArtifactFile): Boolean =
        target(descriptor, file).let { it.isFile && it.length() == file.sizeBytes }

    /** Whether every file of exactly this descriptor is downloaded, whether or not the install was finished. */
    fun downloaded(descriptor: ModelArtifactDescriptor): Boolean =
        readDescriptor(revisionDirectory(descriptor)) == descriptor &&
            descriptor.files.all { downloaded(descriptor, it) }

    fun target(descriptor: ModelArtifactDescriptor, file: ModelArtifactFile): File =
        File(revisionDirectory(descriptor), file.name)

    fun storedBytes(descriptor: ModelArtifactDescriptor): Long =
        revisionDirectory(descriptor).takeIf(File::isDirectory)?.let(::directorySize) ?: 0L

    fun usableBytes(): Long {
        root.mkdirs()
        return root.usableSpace
    }

    /**
     * Marks the revision installed and removes every other stored revision of the same artifact, and the downloads
     * once prepared files replace them.
     */
    fun commit(descriptor: ModelArtifactDescriptor) {
        val directory = revisionDirectory(descriptor)
        File(directory, INSTALLED_MARKER).writeText(checkNotNull(installedStamp(descriptor)))
        if (descriptor.preparation != null) {
            descriptor.files.forEach { File(directory, it.name).delete() }
        }
        artifactDirectory(descriptor.id).listFiles()
            ?.filter { it.isDirectory && it != directory }
            ?.forEach(File::deleteRecursively)
    }

    fun delete(artifact: ModelArtifactId) {
        artifactDirectory(artifact).deleteRecursively()
    }

    fun stored(): List<StoredModelArtifact> {
        return root.listFiles().orEmpty()
            .filter(File::isDirectory)
            .flatMap { artifactDirectory -> artifactDirectory.listFiles().orEmpty().filter(File::isDirectory) }
            .mapNotNull { directory ->
                val descriptor = readDescriptor(directory) ?: return@mapNotNull null
                StoredModelArtifact(
                    descriptor = descriptor,
                    storedBytes = directorySize(directory),
                    complete = installed(descriptor) != null,
                )
            }
            .sortedWith(compareBy({ it.descriptor.displayName }, { it.descriptor.revision }))
    }

    private fun readDescriptor(directory: File): ModelArtifactDescriptor? {
        val file = File(directory, DESCRIPTOR_FILE)
        if (!file.isFile) return null
        return runCatching {
            json.decodeFromString(StoredModelArtifactDescriptor.serializer(), file.readText()).toDescriptor()
        }.getOrNull()
    }

    /** Null when no registered preparer can tell whether the prepared files are current. */
    private fun installedStamp(descriptor: ModelArtifactDescriptor): String? {
        val preparation = descriptor.preparation ?: return descriptor.revision
        val preparer = preparers[preparation.preparer] ?: return null
        return "${descriptor.revision} ${preparer.id}:${preparer.revision}"
    }

    private fun artifactDirectory(artifact: ModelArtifactId): File = File(root, artifact.value)

    private fun revisionDirectory(descriptor: ModelArtifactDescriptor): File =
        File(artifactDirectory(descriptor.id), descriptor.revision)

    private fun directorySize(directory: File): Long =
        directory.walkBottomUp().filter(File::isFile).sumOf(File::length)

    private companion object {
        const val DESCRIPTOR_FILE = "descriptor.json"
        const val INSTALLED_MARKER = "installed"
        const val PREPARING_DIRECTORY = "prepared.partial"
        const val PREPARED_DIRECTORY = "prepared"
    }
}
