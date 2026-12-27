package app.katari.sync.server.localtitle.lookup

import app.katari.localtitle.details.LocalTitleDetails
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import org.slf4j.LoggerFactory
import java.io.IOException
import java.time.Duration

/** Finds what sites that anybody can ask know of titles. They are told the words that are looked for, and no more. */
class TitleLookUp {
    private val client = OkHttpClient.Builder().callTimeout(Duration.ofSeconds(30)).build()

    private val aniList = AniList()
    private val catalogs: Map<EntryType, TitleCatalog> = mapOf(
        EntryType.MANGA to aniList,
        EntryType.BOOK to OpenLibrary(),
        EntryType.ANIME to aniList,
    )

    /** What the site is called that has titles of each type. */
    internal val names: Map<EntryType, String> = catalogs.mapValues { (_, catalog) -> catalog.name }

    /** The titles of [type] that go with [words], best first; null when the site doesn't say. */
    internal suspend fun find(type: EntryType, words: String): List<FoundTitle>? =
        ask(catalogs.getValue(type)) { read(answerTo(request(type, words))) }

    /** What the site says the title of [type] is about that it calls [id] ([FoundTitle.describedBy]); null for nothing. */
    internal suspend fun describe(type: EntryType, id: String): String? =
        ask(catalogs.getValue(type)) { descriptionRequest(id)?.let { readDescription(answerTo(it)) } }

    private suspend fun <T> ask(catalog: TitleCatalog, question: TitleCatalog.() -> T?): T? =
        withContext(Dispatchers.IO) {
            try {
                catalog.question()
            } catch (e: IOException) {
                log.warn("{} can't be asked: {}", catalog.name, e.message)
                null
            } catch (e: IllegalArgumentException) {
                log.warn("{} answered something else than expected", catalog.name, e)
                null
            }
        }

    private fun answerTo(request: Request): String {
        val named = request.newBuilder().header("User-Agent", "katari-sync-server").build()
        return client.newCall(named).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body.string()
        }
    }

    private companion object {
        val log = LoggerFactory.getLogger(TitleLookUp::class.java)
    }
}

/** A site that knows titles. */
internal interface TitleCatalog {
    val name: String

    fun request(type: EntryType, words: String): Request

    /** Fails with an [IllegalArgumentException] when [answer] isn't one to such a request. */
    fun read(answer: String): List<FoundTitle>

    /** Null for a site that describes titles as they are found. */
    fun descriptionRequest(id: String): Request? = null

    fun readDescription(answer: String): String? = null
}

@Serializable
internal class FoundTitle(
    /** What the site says that a title can say of itself; its pictures have addresses instead. */
    val details: LocalTitleDetails,
    /** What tells it from others of the same name. */
    val about: String,
    val cover: String? = null,
    val smallCover: String? = null,
    val background: String? = null,
    /** What the site has to be asked by for what the title is about; null where [details] say it. */
    val describedBy: String? = null,
)
