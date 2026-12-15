package app.katari.image.enhancement.provider.ondevice.user

import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.user.UserUpscaler
import app.katari.image.enhancement.api.user.UserUpscalerAdding
import app.katari.image.enhancement.api.user.UserUpscalerDescription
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong

/**
 * Keeps the models the user adds in `<root>/<key>/`: the net as [UpscalerFiles], and the description it was added with
 * in [ABOUT]. The key is the start of the SHA-256 of the files the model was added from. A model is built in a work
 * folder and moved into place whole, so a folder that holds all of its files is a complete model. A model goes by the
 * name the profile's [descriptions] give it, once it was added or renamed in the profile on any device.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class UserUpscalerLibrary(
    private val root: File,
    private val nets: NcnnNets,
    private val descriptions: UserUpscalerDescriptions,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) : UserUpscalers {
    init {
        // Left by adds the app closed during; none of this run's adds has started yet
        root.listFiles { file -> file.name.startsWith(WORK_PREFIX) }?.forEach(File::deleteRecursively)
    }

    private val stored = MutableStateFlow(load())
    private val ids = AtomicLong()
    private val publishing = Any()

    private val named: StateFlow<List<StoredUserUpscaler>> = stored
        .flatMapLatest { all ->
            if (all.isEmpty()) {
                flowOf(emptyList<StoredUserUpscaler>())
            } else {
                combine(
                    all.map { model ->
                        descriptions.of(model.key).changes().map(model::named)
                    },
                ) { it.toList().byName() }
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, stored.value.map { it.named(descriptions.of(it.key).get()) }.byName())

    override val provider = UserUpscalerCatalog.provider.id

    override val models: StateFlow<List<UserUpscaler>> = named
        .map { all -> all.map(StoredUserUpscaler::model) }
        .stateIn(scope, SharingStarted.Eagerly, named.value.map(StoredUserUpscaler::model))

    val contribution: StateFlow<ImageEnhancementProviderContribution> = named
        .map { UserUpscalerCatalog.contribution(it, nets) }
        .stateIn(scope, SharingStarted.Eagerly, UserUpscalerCatalog.contribution(named.value, nets))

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

    override fun description(preset: ImageEnhancementPresetId): Flow<UserUpscalerDescription?> =
        UserUpscalerCatalog.key(preset)?.let { descriptions.of(it).changes() } ?: flowOf(null)

    override fun rename(preset: ImageEnhancementPresetId, name: String) {
        val trimmed = name.trim().takeIf(String::isNotEmpty) ?: return
        val model = named.value.firstOrNull { it.model.preset == preset } ?: return
        descriptions.of(model.key).set(model.model.description.copy(name = trimmed))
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
            if (complete(target)) {
                describe(target)
                return
            }
            val model = File(work, "model").apply { mkdirs() }
            val built = build(inputs) { File(model, it) }
            val format = built.format
            if (format.scale !in SCALES) {
                throw UnusableModel(UserUpscalerFailure.UnsupportedScale(format.scale, SCALES.last))
            }
            if (format.inputChannels != COLOUR || format.outputChannels != COLOUR) {
                throw UnusableModel(UserUpscalerFailure.NotColour)
            }
            val about = UserUpscalerDescription(
                name = entry.fileName.substringBeforeLast('.'),
                fileName = entry.fileName,
                architecture = built.architecture,
                scale = format.scale,
            )
            File(model, ABOUT).writeText(json.encodeToString(UserUpscalerDescription.serializer(), about))
            target.deleteRecursively()
            if (!model.renameTo(target)) throw IOException("Cannot move ${model.path} into place")
            publish()
            describe(target)
        } finally {
            work.deleteRecursively()
        }
    }

    /**
     * Has the profile describe the model in [directory] as it was added here, unless the profile already knows it from
     * another device, whose name it then keeps.
     */
    private fun describe(directory: File) {
        val synced = descriptions.of(directory.name)
        if (synced.get() == null) readAbout(directory)?.let(synced::set)
    }

    // Adding and removing each publish from their own thread; one at a time, the last reads the latest disk
    private fun publish() = synchronized(publishing) {
        stored.value = load()
    }

    private fun load(): List<StoredUserUpscaler> = root.listFiles().orEmpty()
        .filter(::complete)
        .mapNotNull { directory ->
            val about = readAbout(directory) ?: return@mapNotNull null
            val format = runCatching {
                json.decodeFromString(UpscalerFormat.serializer(), File(directory, UpscalerFiles.FORMAT).readText())
            }.getOrNull() ?: return@mapNotNull null
            StoredUserUpscaler(
                model = UserUpscaler(
                    preset = UserUpscalerCatalog.preset(directory.name),
                    description = about,
                    sizeBytes = directory.walkBottomUp().filter(File::isFile).sumOf(File::length),
                ),
                directory = directory,
                border = format.border,
            )
        }

    private fun List<StoredUserUpscaler>.byName() = sortedBy { it.model.description.name.lowercase() }

    private fun complete(directory: File): Boolean =
        directory.isDirectory && (UpscalerFiles.all + ABOUT).all { File(directory, it).isFile }

    private fun readAbout(directory: File): UserUpscalerDescription? = runCatching {
        json.decodeFromString(UserUpscalerDescription.serializer(), File(directory, ABOUT).readText())
    }.getOrNull()

    private companion object {
        const val ABOUT = "about.json"
        const val WORK_PREFIX = ".adding-"
        const val KEY_LENGTH = 16
        const val COLOUR = 3
        val SCALES = 1..4
        val json = Json { ignoreUnknownKeys = true }
    }
}
