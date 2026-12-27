package app.katari.sync.server.localtitle.lookup

import app.katari.localtitle.details.LocalTitleDetails
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/** Books. What it has as their subjects is too mixed for genres. */
internal class OpenLibrary : TitleCatalog {
    override val name = "Open Library"

    override fun request(type: EntryType, words: String): Request {
        val address = "https://openlibrary.org/search.json".toHttpUrl().newBuilder()
            .addQueryParameter("q", words)
            .addQueryParameter("limit", "10")
            .addQueryParameter("fields", "key,title,author_name,first_publish_year,cover_i")
            .build()
        return Request.Builder().url(address).build()
    }

    override fun read(answer: String): List<FoundTitle> =
        json.decodeFromString<Answer>(answer).books.map { book ->
            val authors = book.authors.distinct().joinToString()
            FoundTitle(
                details = LocalTitleDetails(
                    title = book.title,
                    author = authors.ifEmpty { null },
                ),
                about = listOfNotNull(authors.ifEmpty { null }, book.year).joinToString(" · "),
                cover = book.cover?.let { "$COVERS/$it-L.jpg" },
                smallCover = book.cover?.let { "$COVERS/$it-M.jpg" },
                describedBy = book.key.removePrefix(WORKS),
            )
        }

    override fun descriptionRequest(id: String): Request? = id.takeIf(WORK::matches)
        ?.let { Request.Builder().url("https://openlibrary.org$WORKS$it.json").build() }

    /** It is a text, or an object that has one. */
    override fun readDescription(answer: String): String? =
        when (val description = json.decodeFromString<Work>(answer).description) {
            is JsonPrimitive -> description.contentOrNull
            is JsonObject -> (description["value"] as? JsonPrimitive)?.contentOrNull
            else -> null
        }?.let(::plainDescription)

    @Serializable
    private class Answer(@SerialName("docs") val books: List<Book>)

    @Serializable
    private class Book(
        val key: String,
        val title: String,
        @SerialName("author_name") val authors: List<String> = emptyList(),
        @SerialName("first_publish_year") val year: Int? = null,
        @SerialName("cover_i") val cover: Long? = null,
    )

    @Serializable
    private class Work(val description: JsonElement? = null)

    private companion object {
        const val WORKS = "/works/"
        val WORK = Regex("OL[0-9]+W")
        const val COVERS = "https://covers.openlibrary.org/b/id"
        val json = Json { ignoreUnknownKeys = true }
    }
}
