package eu.kanade.tachiyomi.data.backup.preferences

import app.katari.profiles.core.FileProfileStore
import app.katari.profiles.core.ProfileConstants
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.shouldBe
import okio.Path.Companion.toOkioPath
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.core.common.preference.FilePreferenceStore
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceFilesDirectory
import java.nio.file.Path

class FilePreferenceBackupStoresTest {

    @TempDir
    lateinit var directory: Path

    // File stores keep a profile's private preferences from its private store and its other settings from its profile
    // store, where Android has one store for both. Restoring either into the other store would drop it without a trace,
    // and restoring it into another profile's store would hand it to that profile.
    @Test
    fun `a profile's private and other settings restore into the stores they are read from`() {
        val profileId = 2L
        val privateKey = Preference.privateKey("account_token")
        val backedUp = profileStore("backed-up")
        backedUp.privateStore(profileId).getString(privateKey).set("token")
        backedUp.profileStore(profileId).getString("theme").set("dark")
        val preferences = FilePreferenceBackupStores(backedUp).profilePreferences(profileId)

        val restored = profileStore("restored")
        val stores = FilePreferenceBackupStores(restored)
        preferences.forEach { (key, value) ->
            stores.profileStoreFor(profileId, key).getString(key).set(value as String)
        }

        restored.privateStore(profileId).getString(privateKey).get() shouldBe "token"
        restored.profileStore(profileId).getString("theme").get() shouldBe "dark"
        stores.profilePreferences(ProfileConstants.DEFAULT_PROFILE_ID).shouldBeEmpty()

        // The stores write in the background, and the temporary directory can only be deleted once they have
        listOf(backedUp, restored).forEach { store ->
            listOf(store.profileStore(profileId), store.privateStore(profileId))
                .forEach { (it as FilePreferenceStore).flush() shouldBe true }
        }
    }

    private fun profileStore(name: String) =
        FileProfileStore(PreferenceFilesDirectory(directory.resolve(name).toOkioPath()))
}
