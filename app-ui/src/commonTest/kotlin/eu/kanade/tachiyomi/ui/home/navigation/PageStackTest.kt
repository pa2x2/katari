package eu.kanade.tachiyomi.ui.home.navigation

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PageStackTest {

    @Test
    fun `clicking through pages keeps the series under them`() {
        val series = listOf("Library", "series A")

        series.open("Updates") shouldBe listOf("Library", "series A", "Updates")
        series.open("Updates").open("Settings").open("Library") shouldBe listOf("Library", "series A", "Library")
        series.open("Library") shouldBe listOf("Library")
        listOf("Library", "Settings").open("Library") shouldBe listOf("Library")
    }

    @Test
    fun `going between pages and series does not grow the stack`() {
        var stack = listOf("Library")
        repeat(3) {
            stack = stack + "series A"
            stack = stack.open("Updates") + "series B"
            stack = stack.open("Library")
        }

        stack shouldBe listOf("Library", "Updates", "series B", "Library")
    }

    private fun List<String>.open(page: String) =
        withPageOnTop(page = { page }, isOpened = { it == page }, isPage = { !it.startsWith("series") })
}
