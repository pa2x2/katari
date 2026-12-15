package app.katari.enhancement.runtime.video

import app.katari.enhancement.api.VideoEnhancementFeature
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.PlayerShaders
import app.katari.enhancement.api.provider.runs
import app.katari.enhancement.runtime.catalog.DefaultEnhancementCatalog
import app.katari.model.artifacts.api.ModelArtifactStore
import eu.kanade.tachiyomi.util.lang.Hash
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Hands the player the downloaded files of a preset's shaders where they are, and writes shader texts and second
 * copies into [directory], named by their content.
 */
internal class DefaultVideoEnhancementFeature(
    private val catalog: DefaultEnhancementCatalog,
    private val modelStore: ModelArtifactStore,
    private val directory: () -> File,
    private val ioDispatcher: CoroutineDispatcher,
) : VideoEnhancementFeature {
    override suspend fun shaderFiles(preset: String, after: List<String>): List<String> = withContext(ioDispatcher) {
        val seen = mutableMapOf<File, Int>()
        val upscaling = presetFiles(preset).map { file ->
            // A player given the same file twice runs it once, so a repeat goes under a name of its own
            when (val copy = seen.merge(file, 1, Int::plus) ?: 1) {
                1 -> file
                else -> written(file.readText(), copy)
            }
        }
        (upscaling + after.map { written(it, copy = 1) }).map { it.path }
    }

    private suspend fun presetFiles(preset: String): List<File> {
        val id = preset.takeIf(String::isNotEmpty)?.let { runCatching { EnhancementPresetId(it) }.getOrNull() }
            ?: return emptyList()
        val known = catalog.registry.preset(id)?.takeIf(catalog::runs) ?: return emptyList()
        val work = known.work as? PlayerShaders ?: return emptyList()
        val installed = work.models.associateWith { modelStore.installed(it) ?: return emptyList() }
        return work.files.map { installed.getValue(it.model).file(it.name) }
    }

    private fun written(text: String, copy: Int): File {
        val file = File(directory(), "${Hash.sha256(text).take(NAME_DIGEST_LENGTH)}-$copy.glsl")
        if (!file.exists()) {
            file.parentFile?.mkdirs()
            val partial = File(file.parentFile, "${file.name}.partial")
            partial.writeText(text)
            partial.renameTo(file)
        }
        return file
    }

    private companion object {
        const val NAME_DIGEST_LENGTH = 16
    }
}
