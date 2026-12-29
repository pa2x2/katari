package tachiyomi.domain.entry.model

import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ChapterHeadlineTest {

    @Test
    fun `the number leaves a name that labels it`() {
        assertSoftly {
            headline("Episode 38: The Healer", 38.0) shouldBe ChapterHeadline("The Healer", "38")
            headline("Vol.108 Ch.1122 - The Day the Harbour Froze Over", 1122.0) shouldBe
                ChapterHeadline("Vol.108 · The Day the Harbour Froze Over", "1122")
            headline("Season 2, Episode 05 – Homecoming", 5.0) shouldBe ChapterHeadline("Season 2 · Homecoming", "5")
            headline("Chapter 3260 \u00A0The Fifth Branch", 3260.0) shouldBe ChapterHeadline("The Fifth Branch", "3260")
            headline("Chapter 12.5: 100 Days", 12.5) shouldBe ChapterHeadline("100 Days", "12.5")
            headline("Ch. 19a: Dusk", 19.1, "19a") shouldBe ChapterHeadline("Dusk", "19a")
            headline("#7 - Rain", 7.0) shouldBe ChapterHeadline("Rain", "7")
            headline("3. The Well", 3.0) shouldBe ChapterHeadline("The Well", "3")
            headline("Том 3 Глава 4. Буря", 4.0) shouldBe ChapterHeadline("Том 3 · Буря", "4")
            headline("5. Bölüm: Dönüş", 5.0) shouldBe ChapterHeadline("Dönüş", "5")
            headline("第1120話 港の朝", 1120.0) shouldBe ChapterHeadline("港の朝", "1120")
            headline("第3巻 第12話「港の朝」", 12.0) shouldBe ChapterHeadline("第3巻 · 「港の朝」", "12")
        }
    }

    @Test
    fun `a name stays whole when taking the number out could lose or change words`() {
        listOf(
            "Chapter 35" to 35.0,
            "Vol.2 Ch.35" to 35.0,
            "Extra: A Note From the Author" to 35.5,
            "The 100 Days of Winter, chapter 12" to 12.0,
            "Part 3: The Road" to 3.0,
            "Special 3: The Road" to 3.0,
            "Ch. 12 - 13: The Healer" to 12.0,
            "Ch. 12-13: The Healer" to 12.0,
            "Chapter 12 of the journal" to 12.0,
            "Chapter 12 B" to 12.0,
            "Route 66: The Road" to 66.0,
            "5. Bölüm" to 5.0,
            "4. Серия" to 4.0,
            // The chapter is kept with another number than its name says
            "Chapter 12: The Healer" to 112.0,
            "Chapter 12: The Healer" to -1.0,
        ).forEach { (name, number) ->
            withClue(name) { headline(name, number) shouldBe ChapterHeadline(name, null) }
        }
    }

    private fun headline(name: String, number: Double, text: String? = null) =
        EntryChapter.create().copy(name = name, chapterNumber = number, numberText = text).headline
}
