package eu.kanade.tachiyomi.ui.video.player

import app.katari.entry.interactions.anime.stream.ResolvedStreamCache
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.flow.Flow

internal interface VideoStreamResolver {
    /**
     * The episode's playback options and the stream picked from them. The stream may have no link yet when its source
     * resolves links on demand; [resolveLink] fills it in, so that only the stream about to play costs a request.
     * [onAskSource] is called once the source has to be asked, which an episode on the device never needs.
     */
    suspend operator fun invoke(
        entryId: Long,
        chapterId: Long,
        ownerEntryId: Long = entryId,
        selection: PlaybackSelection? = null,
        onAskSource: () -> Unit = {},
    ): ResolveVideoStream.Result

    /**
     * [result] with its stream's link and type, or the next stream's when that one can't be resolved or reached and the
     * user didn't pick it ([explicitPick]). [resolvedStreams] keeps links for the rest of the player's visit; null
     * resolves every time.
     */
    suspend fun resolveLink(
        result: ResolveVideoStream.Result.Success,
        resolvedStreams: ResolvedStreamCache?,
        explicitPick: Boolean,
    ): ResolveVideoStream.Result

    /** Emits each time an update replaced sources, so that what their old instances answered no longer holds. */
    val sourceReplacements: Flow<Unit>

    /** Returns once an update replaced [source], the instance a result was listed by. */
    suspend fun awaitReplacement(source: UnifiedSource)
}
