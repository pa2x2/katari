package app.katari.localtitle.chapter

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What a chapter's file says about the chapter inside, as a `ComicInfo.xml` or a book does; null is what it leaves out. */
@Serializable
data class ChapterInside(
    val name: String? = null,
    /** As [eu.kanade.tachiyomi.source.entry.SEntryChapter.number] takes it. */
    val number: String? = null,
    val group: String? = null,
    val scanlators: List<String>? = null,
    val language: String? = null,
    /** When it was released, in epoch milliseconds. */
    val date: Long? = null,
) {
    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun of(text: String): ChapterInside = json.decodeFromString(serializer(), text)
    }
}
