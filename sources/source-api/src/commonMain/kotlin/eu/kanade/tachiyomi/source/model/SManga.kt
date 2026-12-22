@file:Suppress("PropertyName")

package eu.kanade.tachiyomi.source.model

import kotlinx.serialization.json.JsonObject
import java.io.Serializable

interface SManga : Serializable {

    var url: String

    var title: String

    /**
     * Alternative titles of the manga: official translations, romanizations or other titles it is known by in
     * different regions or languages.
     *
     * Implementations built before tachiyomix 1.7 have nowhere to keep them, so by default it stays empty.
     *
     * @since tachiyomix 1.7
     */
    var altTitles: List<String>
        get() = emptyList()
        set(_) {}

    var thumbnail_url: String?

    /**
     * URL of the manga's banner image, a wide image shown in headers or detailed views.
     *
     * Implementations built before tachiyomix 1.7 have nowhere to keep it, so by default it stays `null`.
     *
     * @since tachiyomix 1.7
     */
    var banner: String?
        get() = null
        set(_) {}

    var artist: String?

    var author: String?

    var status: Int

    /**
     * Primary language of the manga.
     *
     * Expected to be a valid IETF BCP 47 language tag, for example `"en"`, `"en-US"`, `"zh-Hant"` or `"es-419"`;
     * `"mul"` for multiple languages and `"und"` when undetermined.
     *
     * A `null` value should be treated as [eu.kanade.tachiyomi.source.Source.language].
     *
     * Implementations built before tachiyomix 1.7 have nowhere to keep it, so by default it stays `null`.
     *
     * @see SChapter.language
     * @since tachiyomix 1.7
     */
    var language: String?
        get() = null
        set(_) {}

    /**
     * Language the manga was originally published in, following the same format as [language]. `null` if unknown.
     *
     * Implementations built before tachiyomix 1.7 have nowhere to keep it, so by default it stays `null`.
     *
     * @since tachiyomix 1.7
     */
    var originalLanguage: String?
        get() = null
        set(_) {}

    var description: String?

    @Deprecated("Provide SManga.genres instead")
    var genre: String?

    /**
     * Genres of the manga.
     *
     * Its getter keeps the JVM signature of the `getGenres()` helper extensions built against tachiyomix 1.6 call.
     *
     * @since tachiyomix 1.7
     */
    @Suppress("DEPRECATION")
    var genres: List<String>
        get() = genre.orEmpty().split(", ").map { it.trim() }.filterNot { it.isBlank() }.distinct()
        set(value) {
            genre = value.joinToString().ifEmpty { null }
        }

    var update_strategy: UpdateStrategy

    var initialized: Boolean

    /**
     * Extra metadata associated with the manga.
     *
     * The JSON object is not visible to users and intended for internal or source-specific
     * purposes. Apps may define their own namespaced keys (e.g., `"mihon.*"`) for sources to populate.
     *
     * This allows apps to attach and ask for custom information without affecting the visible
     * manga data.
     *
     * @since tachiyomix 1.6
     */
    var memo: JsonObject

    fun copy() = create().also {
        it.url = url
        it.title = title
        it.altTitles = altTitles
        it.artist = artist
        it.author = author
        it.language = language
        it.originalLanguage = originalLanguage
        it.description = description
        it.genres = genres
        it.status = status
        it.thumbnail_url = thumbnail_url
        it.banner = banner
        it.update_strategy = update_strategy
        it.initialized = initialized
        it.memo = memo
    }

    companion object {
        const val UNKNOWN = 0
        const val ONGOING = 1
        const val COMPLETED = 2
        const val LICENSED = 3
        const val PUBLISHING_FINISHED = 4
        const val CANCELLED = 5
        const val ON_HIATUS = 6

        fun create(): SManga {
            return SMangaImpl()
        }
    }
}
