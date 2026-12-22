@file:Suppress("PropertyName")

package eu.kanade.tachiyomi.source.model

import app.katari.core.common.chapter.ChapterNumberText
import kotlinx.serialization.json.JsonObject
import java.io.Serializable
import kotlin.time.Instant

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

    /**
     * Indicates whether the chapter is currently accessible: open, unlocked by the user, locked, or scheduled to unlock
     * on its own. A locked chapter may need payment, waiting, authentication, or another action before it can be read.
     *
     * Implementations built before tachiyomix 1.7 have nowhere to keep it, so by default it stays [ContentAccess.Open].
     *
     * @see note
     * @since tachiyomix 1.7
     */
    var contentAccess: ContentAccess
        get() = ContentAccess.Open
        set(_) {}

    /**
     * Optional note associated with the chapter.
     *
     * This can include date of availability, locked status, or other context shown to the user
     * alongside the chapter. Content is free-form and source-defined.
     *
     * Implementations built before tachiyomix 1.7 have nowhere to keep it, so by default it stays `null`.
     *
     * @since tachiyomix 1.7
     */
    var note: String?
        get() = null
        set(_) {}

    /**
     * Statistics of the chapter at the source.
     *
     * Implementations built before tachiyomix 1.7 have nowhere to keep them, so by default it stays empty.
     *
     * @since tachiyomix 1.7
     */
    var stats: Stats
        get() = Stats()
        set(_) {}

    /**
     * Volume number in string format.
     *
     * Typically validated using the pattern:
     * ```
     * ^(?:-?\d+(?:\.\d+)?[a-z]?|nan)$
     * ```
     *
     * `null` for unnumbered volumes and the literal `"nan"` for unknown or ambiguous values, which the app may attempt to
     * infer on its own.
     *
     * Implementations built before tachiyomix 1.7 have nowhere to keep it, so by default it stays `"nan"`.
     *
     * @see number
     * @since tachiyomix 1.7
     */
    var volume: String?
        get() = ChapterNumberText.UNKNOWN
        set(_) {}

    @Deprecated("Provide SChapter.number instead")
    var chapter_number: Float

    /**
     * Chapter number in string format.
     *
     * Typically validated using the pattern:
     * ```
     * ^(?:-?\d+(?:\.\d+)?[a-z]?|nan)$
     * ```
     *
     * `null` for unnumbered chapters and the literal `"nan"` for unknown or ambiguous values, which the app may attempt to
     * infer on its own.
     *
     * Implementations built before tachiyomix 1.7 keep only [chapter_number], so by default the number is that one.
     *
     * @see volume
     * @since tachiyomix 1.7
     */
    @Suppress("DEPRECATION")
    var number: String?
        get() = ChapterNumberText.of(chapter_number.toDouble()) ?: ChapterNumberText.UNKNOWN
        set(value) {
            chapter_number = ChapterNumberText.toDecimal(value)?.toFloat() ?: -1f
        }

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

    /**
     * Language of the chapter content.
     *
     * Expected to be a valid IETF BCP 47 language tag, for example `"en"`, `"en-US"`, `"zh-Hant"` or `"es-419"`;
     * `"mul"` for multiple languages and `"und"` when undetermined.
     *
     * A `null` value should be treated as [SManga.language].
     *
     * Implementations built before tachiyomix 1.7 have nowhere to keep it, so by default it stays `null`.
     *
     * @since tachiyomix 1.7
     */
    var language: String?
        get() = null
        set(_) {}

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
        volume = other.volume
        number = other.number
        scanlators = other.scanlators
        language = other.language
        memo = other.memo
        thumbnail = other.thumbnail
        hasMusic = other.hasMusic
        contentAccess = other.contentAccess
        note = other.note
        stats = other.stats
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

    /** @since tachiyomix 1.7 */
    sealed interface ContentAccess {
        /** Readable without unlocking. */
        data object Open : ContentAccess

        /** Unlocked by the user. */
        data object Unlocked : ContentAccess

        /** Needs unlocking before it can be read. */
        data object Locked : ContentAccess

        /** Locked, and unlocks on its own at [unlockAt]. */
        data class Scheduled(val unlockAt: Instant) : ContentAccess
    }

    /**
     * @property views Total number of views, `null` if unknown.
     * @property likes Total number of likes, `null` if unknown.
     * @since tachiyomix 1.7
     */
    data class Stats(
        val views: Long? = null,
        val likes: Long? = null,
    )

    companion object {
        fun create(): SChapter {
            return SChapterImpl()
        }
    }
}
