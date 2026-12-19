package app.katari.enhancement.runtime.video

import app.katari.enhancement.api.VideoEnhancementFeature
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.PlayerShaderFile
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
    override suspend fun shaderFiles(preset: String): List<String> = withContext(ioDispatcher) {
        presetFiles(preset).map { it.path }
    }

    override suspend fun shaderFile(text: String): String = withContext(ioDispatcher) { written(text, copy = 1).path }

    private suspend fun presetFiles(preset: String): List<File> {
        val id = preset.takeIf(String::isNotEmpty)?.let { runCatching { EnhancementPresetId(it) }.getOrNull() }
            ?: return emptyList()
        val known = catalog.registry.preset(id)?.takeIf(catalog::runs) ?: return emptyList()
        val work = known.work as? PlayerShaders ?: return emptyList()
        val installed = work.models.associateWith { modelStore.installed(it) ?: return emptyList() }
        val seen = mutableMapOf<PlayerShaderFile, Int>()
        return work.files.map { file ->
            // A player given the same file twice runs it once, so a repeat goes under a name of its own
            val copy = seen.merge(file, 1, Int::plus) ?: 1
            when (file) {
                is PlayerShaderFile.Downloaded -> installed.getValue(file.model).file(file.name)
                    .let { if (copy == 1) it else written(it.readText(), copy) }
                is PlayerShaderFile.Text -> written(file.text, copy)
            }
        }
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
