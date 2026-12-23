package tachiyomi.domain.library.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LibraryFlagsTest {

    @Test
    fun `persisted sort flag bits replace the previous sort without leaking old bits`() {
        val currentSort = LibrarySort(
            LibrarySort.Type.UnreadCount,
            LibrarySort.Direction.Descending,
        )
        currentSort.flag shouldBe 0b00001100

        val sort = LibrarySort(LibrarySort.Type.DateAdded, LibrarySort.Direction.Ascending)

        (currentSort.flag + sort) shouldBe 0b01011100
    }

    @Test
    fun `the dropped last update check sort is read as the sort in the same order`() {
        LibrarySort.valueOf(0b01001000L) shouldBe
            LibrarySort(LibrarySort.Type.ChapterFetchDate, LibrarySort.Direction.Ascending)
        LibrarySort.deserialize("LAST_MANGA_UPDATE,DESCENDING") shouldBe
            LibrarySort(LibrarySort.Type.ChapterFetchDate, LibrarySort.Direction.Descending)
    }
}
