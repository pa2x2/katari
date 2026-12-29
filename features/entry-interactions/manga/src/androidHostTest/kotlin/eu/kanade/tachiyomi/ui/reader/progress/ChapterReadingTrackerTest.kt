package eu.kanade.tachiyomi.ui.reader.progress

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ChapterReadingTrackerTest {
    private val tracker = ChapterReadingTracker()

    @Test
    fun `turning back into a chapter and forward again does not finish it`() {
        show(chapter = 2, page = 0) shouldBe PageReading.PLACE

        show(chapter = 1, page = 9, turnedBackInto = true) shouldBe PageReading.LOOKED_BACK
        show(chapter = 1, page = 8) shouldBe PageReading.LOOKED_BACK
        show(chapter = 1, page = 9) shouldBe PageReading.LOOKED_BACK
    }

    @Test
    fun `a chapter turned back into is read from its saved place on`() {
        show(chapter = 1, page = 9, saved = 7, turnedBackInto = true) shouldBe PageReading.LOOKED_BACK
        show(chapter = 1, page = 8, saved = 7) shouldBe PageReading.LOOKED_BACK
        show(chapter = 1, page = 7, saved = 7) shouldBe PageReading.PLACE
        show(chapter = 1, page = 8, saved = 7) shouldBe PageReading.PLACE
        show(chapter = 1, page = 9, saved = 8) shouldBe PageReading.END
    }

    @Test
    fun `jumping to the last page does not finish the chapter, even when it is opened there again`() {
        show(chapter = 1, page = 3) shouldBe PageReading.PLACE

        show(chapter = 1, page = 9, saved = 3, jumped = true) shouldBe PageReading.PLACE_AT_END
        show(chapter = 1, page = 9, saved = 9) shouldBe PageReading.PLACE_AT_END

        show(chapter = 2, page = 0) shouldBe PageReading.PLACE
        show(chapter = 1, page = 9, saved = 9, jumped = true) shouldBe PageReading.PLACE_AT_END
    }

    @Test
    fun `opening a chapter where it is saved does not move reading there again`() {
        show(chapter = 1, page = 4, saved = 4) shouldBe PageReading.PLACE
        tracker.readingMoved shouldBe false
        show(chapter = 1, page = 5, saved = 4) shouldBe PageReading.PLACE
        tracker.readingMoved shouldBe true
        // Such as once the window turned
        show(chapter = 1, page = 5, saved = 5) shouldBe PageReading.PLACE
        tracker.readingMoved shouldBe false

        show(chapter = 2, page = 0) shouldBe PageReading.PLACE
        tracker.readingMoved shouldBe true
    }

    private fun show(
        chapter: Long,
        page: Int,
        saved: Int = 0,
        turnedBackInto: Boolean = false,
        jumped: Boolean = false,
    ) = tracker.onPagesShown(
        chapterId = chapter,
        first = page,
        last = page,
        endPage = 9,
        savedPage = saved,
        turnedBackInto = turnedBackInto,
        jumped = jumped,
    )
}
