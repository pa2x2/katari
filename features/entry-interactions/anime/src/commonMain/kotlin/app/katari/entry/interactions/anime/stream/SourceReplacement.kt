package app.katari.entry.interactions.anime.stream

import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.entry.VideoStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.domain.source.service.SourceManager

/*
 * An update of an extension replaces its sources with new instances under the same IDs and closes the old ones, which
 * then can't answer any more, nor serve the streams they run on this device. What an old instance answered no longer
 * holds, and what was still being asked of it is asked of its replacement.
 */

/** [attempt] on [source], and once more on its replacement when it [failed] after an update replaced the source. */
internal suspend fun <R> SourceManager.retryingOnReplacement(
    source: UnifiedSource,
    failed: (R) -> Boolean,
    attempt: suspend (UnifiedSource) -> R,
): R {
    val result = attempt(source)
    if (!failed(result)) return result
    val replacement = get(source.id)?.takeIf { it !== source } ?: return result
    return attempt(replacement)
}

/** Returns once an update replaced [source] with another instance. */
internal suspend fun SourceManager.awaitReplacement(source: UnifiedSource) {
    val _ = sources.first { listed -> listed.any { it.id == source.id && it !== source } }
}

/** Emits each time an update replaced one or more of the sources with other instances. */
internal fun SourceManager.replacements(): Flow<Unit> = flow {
    var previous: Map<Long, UnifiedSource>? = null
    sources.collect { listed ->
        val current = listed.associateBy(UnifiedSource::id)
        val replaced = previous.orEmpty().any { (id, source) -> current[id].let { it != null && it !== source } }
        previous = current
        if (replaced) emit(Unit)
    }
}

/**
 * Whether one of [this]'s links is served on this device, as an Aniyomi extension's loopback server serves the streams
 * its own code produces. Such a stream plays only while the source instance that listed it runs.
 */
internal val VideoStream.servedOnDevice: Boolean
    get() = (listOfNotNull(request?.url) + subtitles.map { it.request.url } + audioTracks.map { it.request.url })
        .any { url -> url.toHttpUrlOrNull()?.host in LOOPBACK_HOSTS }

private val LOOPBACK_HOSTS = setOf("127.0.0.1", "localhost", "::1")
