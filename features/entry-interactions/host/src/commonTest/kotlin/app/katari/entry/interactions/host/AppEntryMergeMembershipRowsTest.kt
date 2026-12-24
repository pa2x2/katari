package app.katari.entry.interactions.host

import app.katari.entry.interactions.merge.host.EntryMergeMembershipSnapshot
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AppEntryMergeMembershipRowsTest {

    @Test
    fun `a merge with one member left, as sync can leave it, reads as no merge instead of failing the library`() {
        // Target 1 merged with 2, and 5 left alone: its other member never synced here
        val rows = listOf(MergedEntryRow(1, 1), MergedEntryRow(1, 2), MergedEntryRow(5, 5))

        rows.toMemberships(profileId = 3) shouldBe listOf(EntryMergeMembershipSnapshot(3, 1, listOf(1, 2)))
    }
}
