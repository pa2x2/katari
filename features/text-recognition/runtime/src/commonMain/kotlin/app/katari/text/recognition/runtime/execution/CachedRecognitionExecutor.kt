package app.katari.text.recognition.runtime.execution

import app.katari.core.common.concurrency.WorkTurns
import app.katari.text.recognition.api.request.TextRecognitionPriority
import app.katari.text.recognition.api.result.RecognizedTextRegion
import app.katari.text.recognition.runtime.cache.TextRecognitionCacheKey
import app.katari.text.recognition.runtime.cache.TextRecognitionResultCache
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Serves results from the cache and otherwise runs recognition one request at a time, by [WorkTurns]: an
 * [TextRecognitionPriority.Interactive] request goes before any waiting background one. A request that waited behind
 * an identical one is answered from the cache it filled.
 */
internal class CachedRecognitionExecutor(
    private val cache: TextRecognitionResultCache,
    private val ioDispatcher: CoroutineDispatcher,
    private val inferenceDispatcher: CoroutineDispatcher,
) {
    private val turns = WorkTurns()

    suspend fun execute(
        key: TextRecognitionCacheKey,
        priority: TextRecognitionPriority,
        recognize: suspend () -> List<RecognizedTextRegion>,
    ): List<RecognizedTextRegion> {
        cached(key)?.let { return it }
        return turns.withTurn({ priority == TextRecognitionPriority.Interactive }) {
            cached(key) ?: withContext(inferenceDispatcher) { recognize() }.also { regions ->
                withContext(ioDispatcher) { cache.write(key, regions) }
            }
        }
    }

    private suspend fun cached(key: TextRecognitionCacheKey): List<RecognizedTextRegion>? =
        withContext(ioDispatcher) { cache.read(key) }
}
