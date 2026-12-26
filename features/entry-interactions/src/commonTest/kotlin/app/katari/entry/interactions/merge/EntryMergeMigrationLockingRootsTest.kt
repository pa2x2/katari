package app.katari.entry.interactions.merge

import app.katari.entry.interactions.merge.host.EntryMergeMembershipSnapshot
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry

class EntryMergeMigrationLockingRootsTest {

    /**
     * Only what its merge holds goes with a show. A season it lists that sits in another merge, or a title a user added
     * to its merge, was left out of the migration as if it went along.
     */
    @Test
    fun `a show brings its own seasons along, not one another merge holds or a title a user added`() = runTest {
        val entries = listOf(entry(SHOW, mergedBySource = true)) +
            listOf(SEASON, SEASON_HELD_ELSEWHERE, ADDED_BY_USER, OTHER).map { entry(it) }
        val host = RecordingEntryMergeHost(
            entries = entries,
            memberships = listOf(
                EntryMergeMembershipSnapshot(PROFILE_ID, SHOW, listOf(SHOW, SEASON, ADDED_BY_USER)),
                EntryMergeMembershipSnapshot(PROFILE_ID, OTHER, listOf(OTHER, SEASON_HELD_ELSEWHERE)),
            ),
            sourceListings = mapOf(SHOW to listOf(SEASON, SEASON_HELD_ELSEWHERE)),
        )

        EntryMergeMigrationCoordinator(host).lockingRoots(entries) shouldBe mapOf(SEASON to entries.first())
    }

    private fun entry(id: Long, mergedBySource: Boolean = false): Entry = Entry.create().copy(
        id = id,
        profileId = PROFILE_ID,
        favorite = true,
        mergedBySource = mergedBySource,
        type = EntryType.ANIME,
        title = "Entry $id",
    )

    private companion object {
        const val PROFILE_ID = 1L
        const val SHOW = 1L
        const val SEASON = 2L
        const val SEASON_HELD_ELSEWHERE = 3L
        const val ADDED_BY_USER = 4L
        const val OTHER = 5L
    }
}
