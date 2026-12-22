package eu.kanade.tachiyomi.source

import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga

/**
 * A source that can find what a URL of its site leads to.
 *
 * @since tachiyomix 1.7
 */
interface ResolvableSource {

    /** Whether this source can resolve [url]. */
    fun isResolvable(url: String): Boolean

    /**
     * What [url] leads to.
     *
     * @throws Exception if it can't be resolved.
     */
    suspend fun resolve(url: String): Resource

    sealed interface Resource {

        /** A manga, at [chapter] when the URL names one. */
        class Manga(
            val manga: SManga,
            val chapter: SChapter? = null,
        ) : Resource
    }
}
