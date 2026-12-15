package app.katari.image.enhancement.provider.ondevice.user

import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.user.UserUpscaler
import app.katari.image.enhancement.api.user.UserUpscalerAdding
import app.katari.image.enhancement.api.user.UserUpscalerDescription
import app.katari.image.enhancement.api.user.UserUpscalerFailure
import app.katari.image.enhancement.api.user.UserUpscalerFile
import app.katari.image.enhancement.api.user.UserUpscalerFiles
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
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/**
 * Keeps the models the user adds in `<root>/<key>/`: the net as [UpscalerFiles], and the description it was added with
 * in [ABOUT]. The key is the start of the SHA-256 of the files the model was added from. A model is built in a work
 * folder and moved into place whole, while sync brings another device's model one file at a time, so only a folder
 * that holds all of its files is a complete model. A model goes by the name the profile's [descriptions] give it, once
 * it was added or renamed in the profile on any device.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class UserUpscalerLibrary(
    private val root: File,
    private val nets: NcnnNets,
    private val descriptions: UserUpscalerDescriptions,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) : UserUpscalers, UserUpscalerFiles {
    init {
        // Left by adds the app closed during; none of this run's adds has started yet
        root.listFiles { file -> file.name.startsWith(WORK_PREFIX) }?.forEach(File::deleteRecursively)
    }

    private val stored = MutableStateFlow(load())
    private val ids = AtomicLong()
    private val folders = Any()
    private val watchers = CopyOnWriteArrayList<(model: String, name: String) -> Unit>()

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
            val directory = stored.value.firstOrNull { it.model.preset == preset }?.directory ?: return@withContext
            synchronized(folders) {
                directory.deleteRecursively()
                publish()
            }
            changed(directory.name)
        }
    }

    override fun file(model: String, name: String): File? = path(model, name)?.takeIf(File::isFile)

    override fun put(model: String, name: String, source: File) {
        val target = path(model, name) ?: return
        synchronized(folders) {
            val directory = checkNotNull(target.parentFile).apply { mkdirs() }
            val temporary = File(directory, "$name$TEMPORARY_SUFFIX")
            try {
                source.copyTo(temporary, overwrite = true)
                Files.move(
                    temporary.toPath(),
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } finally {
                temporary.delete()
            }
            publish()
        }
        watchers.forEach { it(model, name) }
    }

    override fun remove(model: String, name: String) {
        val target = path(model, name) ?: return
        val removed = synchronized(folders) {
            target.delete().also { removed ->
                if (!removed) return@also
                // Only once empty, as the folder's last file goes
                target.parentFile?.delete()
                publish()
            }
        }
        if (removed) watchers.forEach { it(model, name) }
    }

    override fun all(): Map<String, List<String>> = root.listFiles().orEmpty()
        .filter { it.isDirectory && KEY.matches(it.name) }
        .associate { directory -> directory.name to FILES.filter { File(directory, it).isFile } }
        .filterValues(List<String>::isNotEmpty)

    override fun watch(onChange: (model: String, name: String) -> Unit): AutoCloseable {
        watchers += onChange
        return AutoCloseable { watchers -= onChange }
    }

    /** Where [model]'s file [name] is kept, or null for a key or name no model has. */
    private fun path(model: String, name: String): File? =
        if (KEY.matches(model) && name in FILES) File(File(root, model), name) else null

    /** Tells the watchers that every file of [model] may have changed, as when its folder is replaced or removed. */
    private fun changed(model: String) {
        FILES.forEach { name -> watchers.forEach { it(model, name) } }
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
            synchronized(folders) {
                // Files sync brought of the same model, before all of them arrived, give way to the whole one
                target.deleteRecursively()
                if (!model.renameTo(target)) throw IOException("Cannot move ${model.path} into place")
                publish()
            }
            changed(key)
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

    // Adds, removals and sync's writes change folders and publish from their own threads; one at a time, so the last
    // publish reads the latest disk
    private fun publish() = synchronized(folders) {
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
        directory.isDirectory && FILES.all { File(directory, it).isFile }

    private fun readAbout(directory: File): UserUpscalerDescription? = runCatching {
        json.decodeFromString(UserUpscalerDescription.serializer(), File(directory, ABOUT).readText())
    }.getOrNull()

    private companion object {
        const val ABOUT = "about.json"
        const val WORK_PREFIX = ".adding-"
        const val TEMPORARY_SUFFIX = ".part"
        const val KEY_LENGTH = 16
        val KEY = Regex("[0-9a-f]{$KEY_LENGTH}")
        val FILES = UpscalerFiles.all + ABOUT
        const val COLOUR = 3
        val SCALES = 1..4
        val json = Json { ignoreUnknownKeys = true }
    }
}
