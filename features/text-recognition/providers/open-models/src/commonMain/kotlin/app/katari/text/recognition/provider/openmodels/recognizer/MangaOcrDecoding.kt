package app.katari.text.recognition.provider.openmodels.recognizer

import app.katari.model.builder.architectures.visionencoderdecoder.VisionEncoderDecoderBlobs
import app.katari.model.engine.ncnn.NcnnCacheAllocator
import app.katari.model.engine.ncnn.NcnnExtractor
import app.katari.model.engine.ncnn.NcnnNet
import app.katari.model.engine.ncnn.NcnnTensor
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Runs Manga OCR's decoder one token at a time for the beams of one search over [encoded].
 *
 * A beam continues from the self-attention caches its parent's step grew. The decoder grows them in place, so when
 * beams branch from one parent, all but the last of them continue from a copy. The cross-attention caches depend only
 * on the image: the first step makes them and every later step shares them.
 */
internal class MangaOcrDecoding(
    private val decoder: NcnnNet,
    private val encoded: NcnnTensor,
    private val cache: NcnnCacheAllocator,
) : AutoCloseable {
    private val owned = mutableSetOf<NcnnTensor>()
    private var grown: List<List<NcnnTensor>> = emptyList()
    private var cross: List<NcnnTensor>? = null

    suspend fun step(beams: List<MangaOcrBeamSearch.SearchBeam>): List<FloatArray> {
        val users = IntArray(grown.size)
        beams.forEach { if (it.parent >= 0) users[it.parent]++ }
        val stepped = beams.map { beam ->
            currentCoroutineContext().ensureActive()
            val parent = grown.getOrNull(beam.parent)
            val selfCaches = when {
                parent == null -> null
                --users[beam.parent] > 0 -> parent.map { it.copy(cache).owned() }
                else -> parent
            }
            decoder.extract(cache) { extractor -> extractor.run(beam.tokens, selfCaches) }
                .also { selfCaches?.forEach(::release) }
        }
        grown.flatten().forEach(::release)
        grown = stepped.map { it.second }
        return stepped.map { it.first }
    }

    private fun NcnnExtractor.run(tokens: IntArray, selfCaches: List<NcnnTensor>?): Pair<FloatArray, List<NcnnTensor>> {
        input(VisionEncoderDecoderBlobs.TOKEN, intArrayOf(tokens.last()), intArrayOf(1))
        input(VisionEncoderDecoderBlobs.POSITION, intArrayOf(tokens.size - 1), intArrayOf(1))
        input(VisionEncoderDecoderBlobs.ENCODED, encoded)
        SELF_CACHES.forEachIndexed { index, name -> input(name, selfCaches?.get(index)) }
        CROSS_CACHES.forEachIndexed { index, name -> input(name, cross?.get(index)) }
        if (cross == null) cross = CROSS_CACHES.map { extractCache(VisionEncoderDecoderBlobs.grown(it)).owned() }
        val next = SELF_CACHES.map { extractCache(VisionEncoderDecoderBlobs.grown(it)).owned() }
        return extract(VisionEncoderDecoderBlobs.LOGITS).use { it.floats() } to next
    }

    private fun NcnnTensor.owned(): NcnnTensor = also { owned += it }

    private fun release(tensor: NcnnTensor) {
        if (owned.remove(tensor)) tensor.close()
    }

    override fun close() {
        owned.forEach(NcnnTensor::close)
        owned.clear()
    }

    private companion object {
        const val DECODER_LAYERS = 2

        val SELF_CACHES = (0 until DECODER_LAYERS).flatMap {
            listOf(VisionEncoderDecoderBlobs.selfKeys(it), VisionEncoderDecoderBlobs.selfValues(it))
        }
        val CROSS_CACHES = (0 until DECODER_LAYERS).flatMap {
            listOf(VisionEncoderDecoderBlobs.crossKeys(it), VisionEncoderDecoderBlobs.crossValues(it))
        }
    }
}
