package app.katari.entry.interactions.settings

import app.katari.entry.viewer.settings.SourceSuggestions
import app.katari.entry.viewer.settings.ViewerSettingCodecs
import app.katari.entry.viewer.settings.ViewerSettingDefinition
import app.katari.entry.viewer.settings.ViewerSettingId
import app.katari.entry.viewer.settings.ViewerSettingOverride
import app.katari.entry.viewer.settings.ViewerSettingOverrideRepository
import app.katari.entry.viewer.settings.ViewerSettingScope
import app.katari.entry.viewer.settings.ViewerSettingSource
import app.katari.entry.viewer.settings.ViewerSourceSuggestions
import app.katari.entry.viewer.settings.updateEntry
import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore

class DefaultViewerSettingBinderTest {

    private val preference = InMemoryPreferenceStore().getInt("mode", 2)
    private val definition = ViewerSettingDefinition(
        id = ViewerSettingId("test.reader", "mode"),
        scope = ViewerSettingScope.PROFILE_WITH_ENTRY_OVERRIDE,
        processorDefault = 2,
        profilePreference = preference,
        codec = ViewerSettingCodecs.Int,
        validate = { it in 1..3 },
    )
    private val noSuggestions = ViewerSourceSuggestions { flowOf(SourceSuggestions()) }

    @Test
    fun `invalid layers are preserved but ignored`() = runTest {
        preference.set(99)
        val repository = FakeOverrideRepository()
        repository.upsert(ViewerSettingOverride(7, definition.id, "not-an-int", 5))

        val binder = DefaultViewerSettingBinder(repository, backgroundScope, shownAs = { it }, noSuggestions)
        binder.resolve(definition, entryId = 7).run {
            effectiveValue shouldBe 2
            source shouldBe ViewerSettingSource.PROCESSOR_DEFAULT
            invalidProfileValue shouldBe true
            invalidEntryOverride shouldBe true
        }
        repository.get(7, definition.id)?.encodedValue shouldBe "not-an-int"
    }

    @Test
    fun `a merge member reads and changes the values of the title it shows as`() = runTest {
        val repository = FakeOverrideRepository()
        repository.upsert(ViewerSettingOverride(7, definition.id, "3", 5))
        val binder = DefaultViewerSettingBinder(
            repository,
            backgroundScope,
            shownAs = { if (it == 8L) 7L else it },
            noSuggestions,
        )

        val binding = binder.initializeEntry(8).bind(definition)
        binding.state.value.effectiveValue shouldBe 3
        binder.resolve(definition, entryId = 8).effectiveValue shouldBe 3

        binding.setEntryOverride(1)
        repository.get(7, definition.id)?.encodedValue shouldBe "1"
        repository.get(8, definition.id) shouldBe null
    }

    @Test
    fun `picking the profile's value on a series its source suggests another for keeps it as the series' own`() =
        runTest {
            val suggesting = ViewerSettingDefinition(
                id = definition.id,
                scope = definition.scope,
                processorDefault = definition.processorDefault,
                profilePreference = preference,
                codec = definition.codec,
                validate = definition.validate,
                suggest = { suggestions, _ -> suggestions.readingMode?.let { 3 } },
            )
            val repository = FakeOverrideRepository()
            val suggestions = ViewerSourceSuggestions { flowOf(SourceSuggestions(EntryReadingMode.LONG_STRIP)) }
            val binding = DefaultViewerSettingBinder(repository, backgroundScope, shownAs = { it }, suggestions)
                .initializeEntry(7)
                .bind(suggesting)
            binding.state.value.effectiveValue shouldBe 3

            binding.updateEntry(2)
            repository.get(7, definition.id)?.encodedValue shouldBe "2"
            binding.state.first { it.source == ViewerSettingSource.ENTRY }.effectiveValue shouldBe 2

            binding.updateEntry(3)
            repository.get(7, definition.id) shouldBe null
        }
}

private class FakeOverrideRepository : ViewerSettingOverrideRepository {
    private val overrides = MutableStateFlow<Map<Pair<Long, ViewerSettingId>, ViewerSettingOverride>>(emptyMap())

    override suspend fun get(entryId: Long, settingId: ViewerSettingId): ViewerSettingOverride? {
        return overrides.value[entryId to settingId]
    }

    override fun observe(entryId: Long, settingId: ViewerSettingId): Flow<ViewerSettingOverride?> {
        return overrides.map { it[entryId to settingId] }
    }

    override suspend fun getByEntryId(entryId: Long): List<ViewerSettingOverride> {
        return overrides.value.values.filter { it.entryId == entryId }
    }

    override suspend fun getByEntryIds(entryIds: Collection<Long>): Map<Long, List<ViewerSettingOverride>> {
        return overrides.value.values.filter { it.entryId in entryIds }.groupBy(ViewerSettingOverride::entryId)
    }

    override suspend fun countWithValue(settingId: ViewerSettingId, encodedValue: String): Long {
        return overrides.value.values.count { it.settingId == settingId && it.encodedValue == encodedValue }.toLong()
    }

    override suspend fun upsert(override: ViewerSettingOverride) {
        overrides.value = overrides.value + ((override.entryId to override.settingId) to override)
    }

    override suspend fun delete(entryId: Long, settingId: ViewerSettingId) {
        overrides.value = overrides.value - (entryId to settingId)
    }

    override suspend fun deleteByProviderForProfile(providerId: String, profileId: Long) = Unit
}
