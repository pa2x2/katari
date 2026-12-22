@file:Suppress("PropertyName")

package eu.kanade.tachiyomi.data.database.models

import app.katari.core.common.chapter.ChapterNumberText
import app.katari.core.common.extensions.EMPTY
import kotlinx.serialization.json.JsonObject
import tachiyomi.domain.entry.model.joinedScanlators

internal class ChapterImpl : Chapter {

    override var id: Long? = null

    override var manga_id: Long? = null

    override lateinit var url: String

    override lateinit var name: String

    // Backed by scanlators, as SChapterImpl is
    @Deprecated("Provide SChapter.scanlators instead")
    override var scanlator: String?
        get() = scanlators.joinedScanlators()
        set(value) {
            scanlators = listOfNotNull(value?.trim()?.ifEmpty { null })
        }

    override var scanlators: List<String> = emptyList()

    override var read: Boolean = false

    override var bookmark: Boolean = false

    override var date_fetch: Long = 0

    override var date_upload: Long = 0

    // Backed by number, as SChapterImpl is
    @Deprecated("Provide SChapter.number instead")
    override var chapter_number: Float
        get() = ChapterNumberText.toDecimal(number)?.toFloat() ?: -1f
        set(value) {
            number = ChapterNumberText.of(value.toDouble())
        }

    override var number: String? = null

    override var source_order: Int = 0

    override var memo: JsonObject = JsonObject.EMPTY

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || javaClass != other.javaClass) return false

        val chapter = other as Chapter
        if (url != chapter.url) return false
        return id == chapter.id
    }

    override fun hashCode(): Int {
        return url.hashCode() + id.hashCode()
    }
}
