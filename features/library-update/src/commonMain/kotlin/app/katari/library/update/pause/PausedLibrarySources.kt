package app.katari.library.update.pause

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import tachiyomi.domain.source.repository.SourceRepository

/**
 * The paused sources that still have entries in the library. A paused source without any has nothing to leave out, and
 * no screen lists it to resume, so it isn't worth pointing out.
 */
class PausedLibrarySources(
    private val sourcePauses: LibrarySourcePauses,
    private val sourceRepository: SourceRepository,
) {
    fun subscribeCount(): Flow<Int> {
        return combine(sourcePauses.changes(), sourceRepository.getSourcesWithFavoriteCount()) { pauses, sources ->
            sources.count { (source, count) -> count > 0 && source.id in pauses }
        }
    }
}
