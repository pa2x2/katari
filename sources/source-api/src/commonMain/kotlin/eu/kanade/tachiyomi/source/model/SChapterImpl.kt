@file:Suppress("PropertyName")

package eu.kanade.tachiyomi.source.model

import app.katari.core.common.extensions.EMPTY
import kotlinx.serialization.json.JsonObject

class SChapterImpl : SChapter {

    override lateinit var url: String

    override lateinit var name: String

    override var thumbnail: SChapter.Thumbnail? = null

    override var hasMusic: Boolean = false

    override var contentAccess: SChapter.ContentAccess = SChapter.ContentAccess.Open

    override var note: String? = null

    override var chapter_number: Float = -1f

    // Backed by scanlators, so an extension that edits only scanlator on a chapter the app passed in still updates them
    @Deprecated("Provide SChapter.scanlators instead")
    override var scanlator: String?
        get() = scanlators.joinToString().ifEmpty { null }
        set(value) {
            scanlators = listOfNotNull(value?.trim()?.ifEmpty { null })
        }

    override var scanlators: List<String> = emptyList()

    override var date_upload: Long = 0

    override var memo: JsonObject = JsonObject.EMPTY
}
