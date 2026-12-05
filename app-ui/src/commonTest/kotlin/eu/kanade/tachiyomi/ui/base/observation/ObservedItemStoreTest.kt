package eu.kanade.tachiyomi.ui.base.observation

import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.Entry

@OptIn(ExperimentalCoroutinesApi::class)
class ObservedItemStoreTest {

    @Test
    fun `loaded cards share one growing observation, and seeding a page again keeps what was observed`() = runTest {
        val persistedEntries = MutableStateFlow((1L..101L).map(::entry))
        val observedIdSets = mutableListOf<List<Long>>()
        val store = ObservedItemStore<Long, Entry>(
            scope = backgroundScope,
            keyOf = Entry::id,
        ) { entryIds ->
            observedIdSets += entryIds.sorted()
            persistedEntries.map { entries -> entries.filter { it.id in entryIds } }
        }

        val states = (1L..100L).map { id -> store.seed(entry(id)) }
        states.map { it.value?.id } shouldContainExactly (1L..100L).toList()

        advanceTimeBy(51)
        runCurrent()

        observedIdSets shouldContainExactly listOf((1L..100L).toList())

        persistedEntries.value = persistedEntries.value.map { entry ->
            if (entry.id == 50L) entry.copy(favorite = true, title = "Updated") else entry
        }
        runCurrent()

        states[49].value!!.run {
            favorite shouldBe true
            title shouldBe "Updated"
        }
        states[48].value!!.favorite shouldBe false

        val _ = store.seed(entry(101))
        advanceTimeBy(51)
        runCurrent()

        observedIdSets shouldContainExactly listOf(
            (1L..100L).toList(),
            (1L..101L).toList(),
        )

        // A page loaded before entry 1 was added to the library seeds it again, as scrolling back does
        persistedEntries.value = persistedEntries.value.map { entry ->
            if (entry.id == 1L) entry.copy(favorite = true) else entry
        }
        runCurrent()
        val reseededState = store.seed(entry(1))
        (reseededState === states.first()) shouldBe true
        reseededState.value!!.favorite shouldBe true

        persistedEntries.value = persistedEntries.value.map { entry ->
            if (entry.id == 1L) entry.copy(title = "Renamed") else entry
        }
        runCurrent()
        reseededState.value!!.run {
            title shouldBe "Renamed"
            favorite shouldBe true
        }
    }

    private fun entry(id: Long): Entry {
        return Entry.create().copy(
            id = id,
            profileId = 2,
            source = 10,
            url = "/$id",
            title = "Entry $id",
            type = EntryType.MANGA,
        )
    }
}
