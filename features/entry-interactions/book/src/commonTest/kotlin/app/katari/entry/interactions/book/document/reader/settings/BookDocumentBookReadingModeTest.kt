package app.katari.entry.interactions.book.document.reader.settings

import app.katari.entry.interactions.book.publication.BookReadingDirection
import app.katari.entry.interactions.reader.settings.BookDocumentReaderSettings
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.viewer.settings.ResolvedViewerSetting
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ViewerSettingCodecs
import app.katari.entry.viewer.settings.ViewerSettingDefinition
import app.katari.entry.viewer.settings.ViewerSettingId
import app.katari.entry.viewer.settings.ViewerSettingScope
import app.katari.entry.viewer.settings.ViewerSettingSource
import app.katari.entry.viewer.settings.updateEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class BookDocumentBookReadingModeTest {
    @Test
    fun `a title in a right-to-left book keeps the left-to-right mode the profile uses`() = runTest {
        val profile = ProfileReadingMode(BookDocumentReadingMode.PAGED_LTR)
        val mode = BookDocumentBookReadingMode(
            profile,
            MutableStateFlow(BookReadingDirection.RIGHT_TO_LEFT),
            MutableStateFlow(false),
            backgroundScope,
        )

        assertEquals(BookDocumentReadingMode.PAGED_RTL, mode.state.value.effectiveValue)
        assertEquals(BookDocumentReadingMode.PAGED_RTL, mode.state.value.profileDefault)

        mode.updateEntry(BookDocumentReadingMode.PAGED_LTR)
        runCurrent()
        assertEquals(BookDocumentReadingMode.PAGED_LTR, mode.state.value.effectiveValue)

        mode.updateEntry(BookDocumentReadingMode.PAGED_RTL)
        runCurrent()
        assertEquals(null, profile.state.value.entryOverride)
        assertEquals(BookDocumentReadingMode.PAGED_RTL, mode.state.value.effectiveValue)
    }
}

// The profile's reading mode with a title's own on top, resolved the way the app's binder resolves them
private class ProfileReadingMode(private val profileValue: BookDocumentReadingMode) :
    ViewerSettingBinding<BookDocumentReadingMode> {
    private val resolved = MutableStateFlow(resolve(entryOverride = null))

    override val definition = ViewerSettingDefinition(
        id = ViewerSettingId(BookDocumentReaderSettings.SURFACE_ID, BookDocumentReaderPreferences.READING_MODE_KEY),
        scope = ViewerSettingScope.PROFILE_WITH_ENTRY_OVERRIDE,
        processorDefault = BookDocumentReadingMode.SCROLL,
        profilePreference = BookDocumentReaderPreferences(InMemoryPreferenceStore()).readingMode,
        codec = ViewerSettingCodecs.codec(
            encode = BookDocumentReadingMode::name,
            decode = BookDocumentReadingMode::valueOf,
        ),
    )
    override val entryId: Long = 1
    override val state: StateFlow<ResolvedViewerSetting<BookDocumentReadingMode>> = resolved

    override fun resolveProfile() = resolve(entryOverride = null)
    override fun setProfileValue(value: BookDocumentReadingMode) = error("Not set by the reader")
    override fun resetProfileValue() = error("Not set by the reader")
    override suspend fun setEntryOverride(value: BookDocumentReadingMode) {
        resolved.value = resolve(value)
    }
    override suspend fun clearEntryOverride() {
        resolved.value = resolve(entryOverride = null)
    }

    private fun resolve(entryOverride: BookDocumentReadingMode?) = ResolvedViewerSetting(
        effectiveValue = entryOverride ?: profileValue,
        source = if (entryOverride != null) ViewerSettingSource.ENTRY else ViewerSettingSource.PROFILE,
        processorDefault = BookDocumentReadingMode.SCROLL,
        profileValue = profileValue,
        entryOverride = entryOverride,
    )
}
