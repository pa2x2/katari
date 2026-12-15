package app.katari.image.enhancement.provider.ondevice.user

import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.user.UserUpscaler
import app.katari.image.enhancement.api.user.UserUpscalerAdding
import app.katari.image.enhancement.api.user.UserUpscalerFailure
import app.katari.image.enhancement.api.user.UserUpscalerFile
import app.katari.image.enhancement.api.user.UserUpscalers
import app.katari.image.enhancement.spi.contribution.ImageEnhancementProviderContribution
import app.katari.model.builder.architectures.upscaler.UpscalerBuildException
import app.katari.model.builder.architectures.upscaler.UpscalerFiles
import app.katari.model.builder.architectures.upscaler.UpscalerFormat
import app.katari.model.builder.architectures.upscaler.buildCheckpointUpscaler
import app.katari.model.builder.architectures.upscaler.takeNcnnUpscaler
import app.katari.model.engine.ncnn.NcnnModel
import app.katari.model.engine.nets.NcnnNets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong

/**
 * Keeps the models the user adds in `<root>/<key>/`: the net as [UpscalerFiles], and what the user knows it by in
 * [ABOUT]. The key is the start of the SHA-256 of the files the model was added from. A model is built in a work
 * folder and moved into place whole, so a folder that holds all of its files is a complete model.
 */
internal class UserUpscalerLibrary(
    private val root: File,
    private val nets: NcnnNets,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) : UserUpscalers {
    private val stored = MutableStateFlow(load())
    private val ids = AtomicLong()
    private val publishing = Any()

    override val models: StateFlow<List<UserUpscaler>>
        field = MutableStateFlow(stored.value.map { it.model })

    val contribution: StateFlow<ImageEnhancementProviderContribution>
        field = MutableStateFlow(UserUpscalerCatalog.contribution(stored.value, nets))

    override val adding: StateFlow<List<UserUpscalerAdding>>
        field = MutableStateFlow<List<UserUpscalerAdding>>(emptyList())

    override fun addCheckpoint(checkpoint: UserUpscalerFile) = add(checkpoint.name, listOf(checkpoint)) { inputs, out ->
        val built = buildCheckpointUpscaler(inputs.single(), out)
        Built(built.format, built.architecture)
    }

    override fun addNcnn(graph: UserUpscalerFile, weights: UserUpscalerFile) =
        add(graph.name, listOf(graph, weights)) { inputs, out ->
            takeNcnnUpscaler(inputs[0], inputs[1], out)
            val model = NcnnModel(out(UpscalerFiles.GRAPH), out(UpscalerFiles.WEIGHTS), halfPrecision = true)
            val format = probeNcnnUpscaler(model) ?: throw UnusableModel(UserUpscalerFailure.Unreadable)
            out(UpscalerFiles.FORMAT).writeText(json.encodeToString(UpscalerFormat.serializer(), format))
            Built(format, architecture = null)
        }

    override fun dismiss(adding: UserUpscalerAdding) {
        this.adding.update { list -> list.filterNot { it.id == adding.id } }
    }

    override suspend fun rename(preset: ImageEnhancementPresetId, name: String) {
        val trimmed = name.trim().takeIf(String::isNotEmpty) ?: return
        withContext(ioDispatcher) {
            val model = stored.value.firstOrNull { it.model.preset == preset } ?: return@withContext
            val about = readAbout(model.directory) ?: return@withContext
            writeAbout(model.directory, about.copy(name = trimmed))
            publish()
        }
    }

    override suspend fun remove(preset: ImageEnhancementPresetId) {
        withContext(ioDispatcher) {
            stored.value.firstOrNull { it.model.preset == preset }?.directory?.deleteRecursively()
            publish()
        }
    }

    private class Built(val format: UpscalerFormat, val architecture: String?)

    private class UnusableModel(val failure: UserUpscalerFailure) : Exception()

    /**
     * Copies [files] into a work folder, keyed by their digest, then has [build] write the net from the copies through
     * its output, and moves it into place unless the same files were added before.
     */
    private fun add(
        fileName: String,
        files: List<UserUpscalerFile>,
        build: (inputs: List<File>, output: (name: String) -> File) -> Built,
    ) {
        val entry = UserUpscalerAdding(ids.incrementAndGet(), fileName)
        adding.update { it + entry }
        scope.launch(ioDispatcher) {
            val failure = try {
                install(entry, files, build)
                null
            } catch (error: UnusableModel) {
                error.failure
            } catch (error: UpscalerBuildException) {
                when (error) {
                    is UpscalerBuildException.Unreadable -> UserUpscalerFailure.Unreadable
                    is UpscalerBuildException.UnknownArchitecture -> UserUpscalerFailure.UnknownArchitecture
                    is UpscalerBuildException.Unbuildable -> UserUpscalerFailure.Unbuildable
                }
            } catch (_: IOException) {
                UserUpscalerFailure.Storage
            } catch (error: CancellationException) {
                throw error
            } catch (_: RuntimeException) {
                // The builders and ncnn fail anywhere in files nobody vetted
                UserUpscalerFailure.Unbuildable
            }
            adding.update { list ->
                if (failure == null) {
                    list.filterNot { it.id == entry.id }
                } else {
                    list.map { if (it.id == entry.id) it.copy(failure = failure) else it }
                }
            }
        }
    }

    private fun install(
        entry: UserUpscalerAdding,
        files: List<UserUpscalerFile>,
        build: (inputs: List<File>, output: (name: String) -> File) -> Built,
    ) {
        val work = File(root, "$WORK_PREFIX${entry.id}")
        work.deleteRecursively()
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val inputs = files.mapIndexed { index, file ->
                File(work, "input-$index").also { copy ->
                    copy.parentFile?.mkdirs()
                    file.open().use { input ->
                        DigestOutputStream(copy.outputStream(), digest).use { input.copyTo(it) }
                    }
                }
            }
            val key = digest.digest().joinToString("") { "%02x".format(it) }.take(KEY_LENGTH)
            val target = File(root, key)
            if (complete(target)) return
            val model = File(work, "model").apply { mkdirs() }
            val built = build(inputs) { File(model, it) }
            val format = built.format
            if (format.scale !in SCALES) {
                throw UnusableModel(UserUpscalerFailure.UnsupportedScale(format.scale, SCALES.last))
            }
            if (format.inputChannels != COLOUR || format.outputChannels != COLOUR) {
                throw UnusableModel(UserUpscalerFailure.NotColour)
            }
            writeAbout(model, About(entry.fileName.substringBeforeLast('.'), entry.fileName, built.architecture))
            target.deleteRecursively()
            if (!model.renameTo(target)) throw IOException("Cannot move ${model.path} into place")
            publish()
        } finally {
            work.deleteRecursively()
        }
    }

    // Adding, renaming and removing each publish from their own thread; one at a time, the last reads the latest disk
    private fun publish() = synchronized(publishing) {
        val now = load()
        stored.value = now
        models.value = now.map { it.model }
        contribution.value = UserUpscalerCatalog.contribution(now, nets)
    }

    private fun load(): List<StoredUserUpscaler> {
        root.listFiles { file -> file.name.startsWith(WORK_PREFIX) }?.forEach(File::deleteRecursively)
        return root.listFiles().orEmpty()
            .filter(::complete)
            .mapNotNull { directory ->
                val about = readAbout(directory) ?: return@mapNotNull null
                val format = runCatching {
                    json.decodeFromString(UpscalerFormat.serializer(), File(directory, UpscalerFiles.FORMAT).readText())
                }.getOrNull() ?: return@mapNotNull null
                StoredUserUpscaler(
                    model = UserUpscaler(
                        preset = UserUpscalerCatalog.preset(directory.name),
                        name = about.name,
                        fileName = about.fileName,
                        architecture = about.architecture,
                        scale = format.scale,
                        sizeBytes = directory.walkBottomUp().filter(File::isFile).sumOf(File::length),
                    ),
                    directory = directory,
                    border = format.border,
                )
            }
            .sortedBy { it.model.name.lowercase() }
    }

    private fun complete(directory: File): Boolean =
        directory.isDirectory && (UpscalerFiles.all + ABOUT).all { File(directory, it).isFile }

    private fun readAbout(directory: File): About? =
        runCatching { json.decodeFromString(About.serializer(), File(directory, ABOUT).readText()) }.getOrNull()

    private fun writeAbout(directory: File, about: About) {
        File(directory, ABOUT).writeText(json.encodeToString(About.serializer(), about))
    }

    /** What the user knows a model by; [architecture] is null for a ready ncnn model. */
    @Serializable
    private data class About(val name: String, val fileName: String, val architecture: String?)

    private companion object {
        const val ABOUT = "about.json"
        const val WORK_PREFIX = ".adding-"
        const val KEY_LENGTH = 16
        const val COLOUR = 3
        val SCALES = 1..4
        val json = Json { ignoreUnknownKeys = true }
    }
}
