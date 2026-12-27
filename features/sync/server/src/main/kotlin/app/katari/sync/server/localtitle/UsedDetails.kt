package app.katari.sync.server.localtitle

import kotlinx.serialization.Serializable

/** What the account's titles say already, to be offered where the same is written of another. */
@Serializable
internal class UsedDetails(val author: List<UsedText>, val genre: List<UsedText>) {
    companion object {
        fun of(titles: List<ListedLocalTitle>) = UsedDetails(
            author = used(titles.mapNotNull { it.author }),
            genre = used(titles.flatMap { it.genre }),
        )

        private fun used(texts: List<String>): List<UsedText> = texts
            .map(String::trim)
            .filter(String::isNotEmpty)
            .groupBy(String::lowercase)
            .map { (_, same) -> UsedText(same.first(), titles = same.size) }
            .sortedWith(compareByDescending(UsedText::titles).thenBy(String.CASE_INSENSITIVE_ORDER, UsedText::text))
    }
}

@Serializable
internal class UsedText(val text: String, val titles: Int)
