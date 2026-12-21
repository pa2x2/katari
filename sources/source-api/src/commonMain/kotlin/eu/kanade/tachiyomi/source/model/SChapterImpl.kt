@file:Suppress("PropertyName")

package eu.kanade.tachiyomi.source.model

import app.katari.core.common.extensions.EMPTY
import kotlinx.serialization.json.JsonObject

class SChapterImpl : SChapter {

    override lateinit var url: String

    override lateinit var name: String

    override var thumbnail: SChapter.Thumbnail? = null

    override var hasMusic: Boolean = false

    override var chapter_number: Float = -1f

    override var scanlator: String? = null

    override var date_upload: Long = 0

    override var memo: JsonObject = JsonObject.EMPTY
}
