package app.katari.sync.server.localtitle.editor

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TitleFindingTest {

    @Test
    fun `what is dropped becomes the titles a person would tell apart`() {
        found("Show/Season 1/S01E01.mkv", "Show/Season 2/S02E01.mkv", "Show/cover.jpg") shouldBe
            mapOf("Show" to listOf("Season 1/S01E01.mkv", "Season 2/S02E01.mkv", "cover.jpg"))
        found("Shelf/Emma/Emma.epub", "Shelf/Persuasion/Persuasion.epub") shouldBe
            mapOf("Emma" to listOf("Emma.epub"), "Persuasion" to listOf("Persuasion.epub"))
        found("Saga/Saga 1.cbz", "Saga/Saga 2.cbz") shouldBe mapOf("Saga" to listOf("Saga 1.cbz", "Saga 2.cbz"))
        found("Comic/Chapter 1/1.png", "Comic/Chapter 1/2.png", "Comic/Chapter 1/3.png") shouldBe
            mapOf("Comic" to listOf("Chapter 1/1.png", "Chapter 1/2.png", "Chapter 1/3.png"))
        // Loose files
        found("Emma.epub", "1984.epub", "Persuasion.epub") shouldBe
            mapOf(
                "Emma" to listOf("Emma.epub"),
                "1984" to listOf("1984.epub"),
                "Persuasion" to listOf("Persuasion.epub"),
            )
        found(
            "[Group] Show - 01 [1080p].mkv",
            "[Group] Show - 02 [1080p].mkv",
            "[Group] Show - 02 [1080p].en.srt",
            "notes.txt",
            "Film.mkv",
        ) shouldBe
            mapOf(
                "Show" to listOf(
                    "[Group] Show - 01 [1080p].mkv",
                    "[Group] Show - 02 [1080p].mkv",
                    "[Group] Show - 02 [1080p].en.srt",
                ),
                "Film" to listOf("Film.mkv"),
                null to listOf("notes.txt"),
            )
        found("Emma.epub", "Persuasion.epub", isOneTitle = true) shouldBe
            mapOf("" to listOf("Emma.epub", "Persuasion.epub"))
    }

    /** Where the files of each title lie in it, by its name; those no title takes are under null. */
    private fun found(vararg paths: String, isOneTitle: Boolean = false): Map<String?, List<String>> {
        val found = findTitles(DroppedFiles(paths.toList(), isOneTitle))
        return buildMap {
            found.titles.forEach { title -> put(title.name, title.files.map { it.path }) }
            if (found.unused.isNotEmpty()) put(null, found.unused)
        }
    }
}
