package app.katari.sync.server.localtitle.lookup

import app.katari.core.common.entry.EntryStatus
import app.katari.localtitle.details.LocalTitleDetails
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Comics and anime. */
internal class AniList : TitleCatalog {
    override val name = "AniList"

    override fun request(type: EntryType, words: String): Request {
        val body = buildJsonObject {
            put("query", QUERY)
            putJsonObject("variables") {
                put("words", words)
                put("type", if (type == EntryType.ANIME) "ANIME" else "MANGA")
            }
        }
        return Request.Builder()
            .url("https://graphql.anilist.co")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
    }

    override fun read(answer: String): List<FoundTitle> =
        json.decodeFromString<Answer>(answer).data.page.media.mapNotNull { it.toFound() }

    private fun Media.toFound(): FoundTitle? {
        val names = listOfNotNull(title.english, title.romaji, title.native).distinct()
        val author = peopleOf(AUTHOR_ROLES)
        return FoundTitle(
            details = LocalTitleDetails(
                title = names.firstOrNull() ?: return null,
                alternativeTitles = names.drop(1).ifEmpty { null },
                author = author,
                artist = peopleOf(ARTIST_ROLES),
                description = description?.let(::plainDescription),
                genre = genres.ifEmpty { null },
                status = STATUSES[status],
            ),
            about = listOfNotNull(author, FORMATS[format], startDate?.year).joinToString(" · "),
            cover = coverImage?.large,
            smallCover = coverImage?.medium,
            background = bannerImage,
        )
    }

    /** Those who did one of [roles], which AniList may say more of, such as "Story (chapters 1-20)". */
    private fun Media.peopleOf(roles: Set<String>): String? = staff?.edges.orEmpty()
        .filter { it.role?.substringBefore(" (") in roles }
        .mapNotNull { it.node?.name?.full }
        .distinct()
        .joinToString()
        .ifEmpty { null }

    @Serializable
    private class Answer(val data: Data)

    @Serializable
    private class Data(@SerialName("Page") val page: Page)

    @Serializable
    private class Page(val media: List<Media>)

    @Serializable
    private class Media(
        val title: Names,
        val description: String? = null,
        val format: String? = null,
        val status: String? = null,
        val startDate: Day? = null,
        val genres: List<String> = emptyList(),
        val coverImage: Cover? = null,
        val bannerImage: String? = null,
        val staff: Staff? = null,
    )

    @Serializable
    private class Names(val english: String? = null, val romaji: String? = null, val native: String? = null)

    @Serializable
    private class Day(val year: Int? = null)

    @Serializable
    private class Cover(@SerialName("extraLarge") val large: String? = null, val medium: String? = null)

    @Serializable
    private class Staff(val edges: List<Work> = emptyList())

    @Serializable
    private class Work(val role: String? = null, val node: Person? = null)

    @Serializable
    private class Person(val name: PersonName? = null)

    @Serializable
    private class PersonName(val full: String? = null)

    private companion object {
        const val QUERY = "query(\$words: String, \$type: MediaType) { Page(perPage: 10) { " +
            "media(search: \$words, type: \$type) { title { english romaji native } description(asHtml: false) " +
            "format status startDate { year } genres coverImage { extraLarge medium } bannerImage " +
            "staff(perPage: 10, sort: RELEVANCE) { edges { role node { name { full } } } } } } }"

        val AUTHOR_ROLES = setOf("Story & Art", "Story", "Original Story", "Original Creator")
        val ARTIST_ROLES = setOf("Story & Art", "Art")

        val STATUSES = mapOf(
            "RELEASING" to EntryStatus.ONGOING,
            "FINISHED" to EntryStatus.COMPLETED,
            "NOT_YET_RELEASED" to EntryStatus.UPCOMING,
            "CANCELLED" to EntryStatus.CANCELLED,
            "HIATUS" to EntryStatus.ON_HIATUS,
        )

        val FORMATS = mapOf(
            "MANGA" to "Comic",
            "NOVEL" to "Novel",
            "ONE_SHOT" to "One-shot",
            "TV" to "Series",
            "TV_SHORT" to "Short series",
            "MOVIE" to "Film",
            "SPECIAL" to "Special",
            "OVA" to "OVA",
            "ONA" to "ONA",
            "MUSIC" to "Music video",
        )

        val json = Json { ignoreUnknownKeys = true }
    }
}
