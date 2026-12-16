package app.katari.enhancement.provider.ondevice.user

import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.PlayerShaders
import app.katari.enhancement.api.user.UserUpscaler
import app.katari.enhancement.api.user.UserUpscalerAdding
import app.katari.enhancement.api.user.UserUpscalerDescription
import app.katari.enhancement.api.user.UserUpscalerFailure
import app.katari.enhancement.api.user.UserUpscalerFile
import app.katari.enhancement.api.user.UserUpscalers
import app.katari.enhancement.spi.contribution.EnhancementProviderContribution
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
import java.io.File
import java.io.IOException
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong

/**
 * The upscalers the user adds, each kept as its package in [packages] under a key: the start of the SHA-256 of the
 * files it was added from. A model goes by the name the profile's [descriptions] give it, once it was added or renamed
 * in the profile on any device. Sync changes [packages] too, and every change, whoever makes it, lists the models anew.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class UserUpscalerLibrary(
    private val packages: UserUpscalerPackages,
    private val nets: NcnnNets,
    private val descriptions: UserUpscalerDescriptions,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) : UserUpscalers {
    private val stored = MutableStateFlow(load())
    private val ids = AtomicLong()

    // For as long as the app runs, as the library does
    private val listening = packages.watch { publish() }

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

    val contribution: StateFlow<EnhancementProviderContribution> = named
        .map { UserUpscalerCatalog.contribution(it, nets) }
        .stateIn(scope, SharingStarted.Eagerly, UserUpscalerCatalog.contribution(named.value, nets))

    override val adding: StateFlow<List<UserUpscalerAdding>>
        field = MutableStateFlow<List<UserUpscalerAdding>>(emptyList())

    override fun addCheckpoint(checkpoint: UserUpscalerFile) = add(checkpoint.name, listOf(checkpoint)) { inputs, out ->
        val built = buildCheckpointUpscaler(inputs.single(), out)
        Built.Net(built.format, built.architecture)
    }

    override fun addNcnn(graph: UserUpscalerFile, weights: UserUpscalerFile) =
        add(graph.name, listOf(graph, weights)) { inputs, out ->
            takeNcnnUpscaler(inputs[0], inputs[1], out)
            val model = NcnnModel(out(UpscalerFiles.GRAPH), out(UpscalerFiles.WEIGHTS), halfPrecision = true)
            val format = probeNcnnUpscaler(model) ?: throw UnusableModel(UserUpscalerFailure.Unreadable)
            Built.Net(format, architecture = null)
        }

    override fun addShader(shader: UserUpscalerFile) = add(shader.name, listOf(shader)) { inputs, _ ->
        val text = inputs.single().readText()
        val directives = UserShaderDirectives(text)
        when {
            directives.hooks == 0 -> throw UnusableModel(UserUpscalerFailure.ShaderWithoutHook)
            directives.params -> throw UnusableModel(UserUpscalerFailure.ShaderSettings)
            directives.passTextures > PlayerShaders.MOST_PASS_TEXTURES ->
                throw UnusableModel(UserUpscalerFailure.ShaderTextures(directives.passTextures))
        }
        Built.Shader(text, directives.scale)
    }

    override fun dismiss(adding: UserUpscalerAdding) {
        this.adding.update { list -> list.filterNot { it.id == adding.id } }
    }

    override fun description(preset: EnhancementPresetId): Flow<UserUpscalerDescription?> =
        UserUpscalerCatalog.key(preset)?.let { descriptions.of(it).changes() } ?: flowOf(null)

    override fun rename(preset: EnhancementPresetId, name: String) {
        val trimmed = name.trim().takeIf(String::isNotEmpty) ?: return
        val model = named.value.firstOrNull { it.model.preset == preset } ?: return
        descriptions.of(model.key).set(model.model.description.copy(name = trimmed))
    }

    override suspend fun remove(preset: EnhancementPresetId) {
        val key = stored.value.firstOrNull { it.model.preset == preset }?.key ?: return
        withContext(ioDispatcher) { packages.remove(key) }
    }

    private sealed interface Built {
        val architecture: String?
        val scale: Int

        class Net(val format: UpscalerFormat, override val architecture: String?) : Built {
            override val scale: Int get() = format.scale
        }

        class Shader(val text: String, override val scale: Int) : Built {
            override val architecture: String get() = SHADER_LANGUAGE
        }
    }

    private class UnusableModel(val failure: UserUpscalerFailure) : Exception()

    /**
     * Copies [files] into a scratch folder, keyed by their digest, then has [build] make the upscaler from the copies,
     * writing a net's files through its output, and packs it into place unless the same files were added before.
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
        val work = packages.scratchFolder()
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val inputs = files.mapIndexed { index, file ->
                File(work, "input-$index").also { copy ->
                    file.open().use { input ->
                        DigestOutputStream(copy.outputStream(), digest).use { input.copyTo(it) }
                    }
                }
            }
            val key = digest.digest().joinToString("") { "%02x".format(it) }.take(KEY_LENGTH)
            // A package this app can't read, from a newer one, gives way to the model built here
            packages.file(key)?.let(UserUpscalerPackage::read)?.let { existing ->
                describe(key, existing.about)
                return
            }
            val model = File(work, "model").apply { mkdirs() }
            val built = build(inputs) { File(model, it) }
            if (built is Built.Net) check(built.format)
            val about = UserUpscalerDescription(
                name = entry.fileName.substringBeforeLast('.'),
                fileName = entry.fileName,
                architecture = built.architecture,
                scale = built.scale,
            )
            val packed = File(work, key)
            when (built) {
                is Built.Net -> UserUpscalerPackage.writeNet(
                    packed,
                    about,
                    built.format,
                    File(model, UpscalerFiles.GRAPH),
                    File(model, UpscalerFiles.WEIGHTS),
                )
                is Built.Shader -> UserUpscalerPackage.writeShader(packed, about, built.text)
            }
            packages.place(key, packed)
            describe(key, about)
        } finally {
            work.deleteRecursively()
        }
    }

    private fun check(format: UpscalerFormat) {
        if (format.scale !in SCALES) {
            throw UnusableModel(UserUpscalerFailure.UnsupportedScale(format.scale, SCALES.last))
        }
        if (format.inputChannels != COLOUR || format.outputChannels != COLOUR) {
            throw UnusableModel(UserUpscalerFailure.NotColour)
        }
    }

    /**
     * Has the profile describe model [key] as [about] says it was added, unless the profile already knows it from
     * another device, whose name it then keeps.
     */
    private fun describe(key: String, about: UserUpscalerDescription) {
        val synced = descriptions.of(key)
        if (synced.get() == null) synced.set(about)
    }

    // Adds, removals and sync's writes change packages from their own threads; one at a time, so the last publish
    // reads the latest disk
    @Synchronized
    private fun publish() {
        stored.value = load()
    }

    private fun load(): List<StoredUserUpscaler> = packages.all().mapNotNull { key ->
        val file = packages.file(key) ?: return@mapNotNull null
        val contents = UserUpscalerPackage.read(file) ?: return@mapNotNull null
        StoredUserUpscaler(
            model = UserUpscaler(
                preset = UserUpscalerCatalog.preset(key),
                description = contents.about,
                sizeBytes = file.length(),
            ),
            key = key,
            content = contents.content,
        )
    }

    private fun List<StoredUserUpscaler>.byName() = sortedBy { it.model.description.name.lowercase() }

    private companion object {
        const val KEY_LENGTH = 16
        const val COLOUR = 3
        const val SHADER_LANGUAGE = "GLSL"
        val SCALES = 1..4
    }
}
