package eu.kanade.tachiyomi.data.backup.restore.restorers

import app.katari.domain.extension.model.ContentWarning
import app.katari.profiles.core.ProfileStore
import app.katari.text.recognition.api.configuration.TextRecognitionPreferenceKeys
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BooleanPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import eu.kanade.tachiyomi.data.backup.preferences.PreferenceBackupStores
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.FakePreferenceStore

class PreferenceRestorerTest {

    // A backup made before content warnings hid NSFW extensions, and the restored profile would load them
    @Test
    fun `a backup's hidden NSFW extensions stay hidden in the restored profile`() = runTest {
        val profile = FakePreferenceStore()
        val restorer = restorer(profile)

        restorer.restoreAppForProfile(
            profileId = 2L,
            preferences = listOf(
                BackupPreference(SourcePreferences.LEGACY_SHOW_NSFW_SOURCE_KEY, BooleanPreferenceValue(false)),
            ),
            backupCategories = null,
            includeGlobalRestore = false,
            scheduleJobs = false,
        )

        assertEquals(setOf(ContentWarning.SAFE), SourcePreferences.enabledContentWarnings(profile).get())
        assertFalse(profile.getBoolean(SourcePreferences.LEGACY_SHOW_NSFW_SOURCE_KEY, true).isSet())
    }

    // A backup or synced device from before the open-models rename, whose overridden languages would stop reading
    @Test
    fun `a backup's text recognition choices follow the provider's renamed IDs`() = runTest {
        val profile = FakePreferenceStore()

        restorer(profile).restoreAppForProfile(
            profileId = 2L,
            preferences = listOf(
                BackupPreference(TextRecognitionPreferenceKeys.PROVIDER, StringPreferenceValue("onnx")),
                BackupPreference(
                    TextRecognitionPreferenceKeys.OVERRIDE_LANGUAGES,
                    StringSetPreferenceValue(setOf("en", "ja")),
                ),
                BackupPreference(
                    TextRecognitionPreferenceKeys.SELECTION.key("en"),
                    StringPreferenceValue("preset:onnx.comics-english"),
                ),
                BackupPreference(
                    TextRecognitionPreferenceKeys.SELECTION.key("ja"),
                    StringPreferenceValue("staged:onnx.comic-text-and-bubble-detector:mlkit.recognizer"),
                ),
            ),
            backupCategories = null,
            includeGlobalRestore = false,
            scheduleJobs = false,
        )

        assertEquals("open-models", profile.getString(TextRecognitionPreferenceKeys.PROVIDER).get())
        assertEquals(
            "preset:open-models.comics-english",
            profile.getString(TextRecognitionPreferenceKeys.SELECTION.key("en")).get(),
        )
        assertEquals(
            "staged:open-models.comic-text-and-bubble-detector:mlkit.recognizer",
            profile.getString(TextRecognitionPreferenceKeys.SELECTION.key("ja")).get(),
        )
    }

    private fun restorer(profile: FakePreferenceStore) = PreferenceRestorer(
        getCategories = mockk(),
        preferenceStore = FakePreferenceStore(),
        profileStore = mockk<ProfileStore> { every { profileStore(2L) } returns profile },
        preferenceStores = mockk<PreferenceBackupStores> {
            every { profilePreferences(2L) } answers { profile.getAll() }
            every { profileStoreFor(2L, any()) } returns profile
        },
        sourcePreferenceStores = mockk(),
        libraryUpdateSchedule = mockk(),
        backupCreateSchedule = mockk(),
        categoryRepository = mockk(),
        updateRulesRepository = mockk(),
    )
}
