@file:Suppress("PropertyName")

package eu.kanade.tachiyomi.source.model

import kotlinx.serialization.json.JsonObject
import java.io.Serializable

interface SChapter : Serializable {

    var url: String

    var name: String

    /**
     * Thumbnail image of the chapter, `null` if the source has none for it.
     *
     * Implementations built before tachiyomix 1.7 have nowhere to keep it, so by default it stays `null`.
     *
     * @since tachiyomix 1.7
     */
    var thumbnail: Thumbnail?
        get() = null
        set(_) {}

    /**
     * Whether the chapter has background music.
     *
     * Implementations built before tachiyomix 1.7 have nowhere to keep it, so by default it stays `false`.
     *
     * @see Page.musicKey
     * @since tachiyomix 1.7
     */
    var hasMusic: Boolean
        get() = false
        set(_) {}

    var chapter_number: Float

    @Deprecated("Provide SChapter.scanlators instead")
    var scanlator: String?

    /**
     * Scanlators of the chapter, in the order the source credits them.
     *
     * Implementations built before tachiyomix 1.7 keep only [scanlator], so by default the list is that one name.
     *
     * @since tachiyomix 1.7
     */
    @Suppress("DEPRECATION")
    var scanlators: List<String>
        get() = listOfNotNull(scanlator?.trim()?.ifEmpty { null })
        set(value) {
            scanlator = value.joinToString().ifEmpty { null }
        }

    var date_upload: Long

    /**
     * Extra metadata associated with the chapter.
     *
     * The JSON object is not visible to users and intended for internal or source-specific
     * purposes. Apps may define their own namespaced keys (e.g., `"mihon.*"`) for sources to populate.
     *
     * This allows apps to attach and ask for custom information without affecting the visible
     * chapter data.
     *
     * @since tachiyomix 1.6
     */
    var memo: JsonObject

    fun copyFrom(other: SChapter) {
        name = other.name
        url = other.url
        date_upload = other.date_upload
        chapter_number = other.chapter_number
        scanlators = other.scanlators
        memo = other.memo
        thumbnail = other.thumbnail
        hasMusic = other.hasMusic
    }

    /**
     * Thumbnail image of a chapter.
     *
     * @property url Absolute URL of the image.
     * @property aspectRatio Width divided by height of the image.
     * @since tachiyomix 1.7
     */
    class Thumbnail(
        val url: String,
        val aspectRatio: Double = 1.0,
    )

    companion object {
        fun create(): SChapter {
            return SChapterImpl()
        }
    }
}
