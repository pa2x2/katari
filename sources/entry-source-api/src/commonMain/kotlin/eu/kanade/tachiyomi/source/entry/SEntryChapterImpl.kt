package eu.kanade.tachiyomi.source.entry

import app.katari.core.common.chapter.ChapterNumberText
import app.katari.core.common.extensions.EMPTY
import kotlinx.serialization.json.JsonObject

/**
 * Default mutable implementation returned by [SEntryChapter.create].
 *
 * @suppress Use [SEntryChapter.create] instead of depending on this implementation class.
 */
class SEntryChapterImpl : SEntryChapter {

    override lateinit var url: String

    override lateinit var name: String

    override var dateUpload: Long = 0

    // Backed by number, so a source that sets only chapterNumber still gives the chapter one
    @Deprecated("Set number instead")
    override var chapterNumber: Double
        get() = ChapterNumberText.toDecimal(number) ?: -1.0
        set(value) {
            number = ChapterNumberText.of(value) ?: SEntryChapter.UNKNOWN_NUMBER
        }

    override var number: String? = SEntryChapter.UNKNOWN_NUMBER

    // Backed by scanlators, so a source that sets only scanlator still fills the list
    override var scanlator: String?
        get() = scanlators.joinToString().ifEmpty { null }
        set(value) {
            scanlators = listOfNotNull(value?.trim()?.ifEmpty { null })
        }

    override var scanlators: List<String> = emptyList()

    override var language: String? = null

    override var summary: String? = null

    override var previewUrl: String? = null

    override var previewAspectRatio: Float? = null

    override var kind: ChapterKind = ChapterKind.REGULAR

    override var group: String? = null

    override var hasMusic: Boolean = false

    override var access: ChapterAccess = ChapterAccess.Open

    override var note: String? = null

    override var counts: ChapterCounts = ChapterCounts()

    override var dateText: String? = null

    override var memo: JsonObject = JsonObject.EMPTY
}
