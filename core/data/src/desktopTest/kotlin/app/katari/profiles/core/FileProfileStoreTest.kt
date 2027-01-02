package app.katari.profiles.core

import io.kotest.matchers.shouldBe
import okio.Path.Companion.toOkioPath
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.core.common.preference.FilePreferenceStore
import tachiyomi.core.common.preference.PreferenceFilesDirectory
import java.nio.file.Path
import kotlin.io.path.exists

class FileProfileStoreTest {

    @TempDir
    lateinit var directory: Path

    // Android opens a new view of its one preference file on every call. Opening a new store per call here would put two
    // stores on one file, and whichever wrote last would drop the other's values.
    @Test
    fun `a profile's stores are the same addressed as the current profile or by ID, and none is the base store`() {
        val store = store()
        store.profileStore().getString("key").set("profile")
        store.appStateStore().getString("key").set("app state")
        store.privateStore().getString("key").set("private")

        val profileId = ProfileConstants.DEFAULT_PROFILE_ID
        store.profileStore(profileId).getString("key").get() shouldBe "profile"
        store.appStateStore(profileId).getString("key").get() shouldBe "app state"
        store.privateStore(profileId).getString("key").get() shouldBe "private"
        store.basePreferenceStore().getString("key").get() shouldBe ""

        store.writeOut(profileId)
    }

    // Preference classes take their store once, before any switch, and profile IDs are reused once the highest is
    // deleted. A store fixed to the profile active when it was taken would keep writing the profile that was left, and
    // a deleted profile's file would hand its values to the next profile given its ID.
    @Test
    fun `settings follow a profile switch, and a deleted profile's settings don't return with its ID`() {
        val store = store()
        val theme = store.profileStore().getString("theme")
        theme.set("dark")

        store.setCurrentProfileId(2L)
        theme.get() shouldBe ""
        theme.set("light")
        store.profileStore(ProfileConstants.DEFAULT_PROFILE_ID).getString("theme").get() shouldBe "dark"

        store.deleteProfileState(2L)
        theme.get() shouldBe ""
        directory.resolve("profiles/2").exists() shouldBe false

        store.writeOut(ProfileConstants.DEFAULT_PROFILE_ID)
    }

    // Each profile keeps its preferences in files of their own, under the keys the shared ones use, so a key
    // can't tell a setting of the profile from one every profile shares.
    @Test
    fun `preferences of a profile's stores are the profile's, and those of the base store are shared`() {
        val store = store()

        store.isProfilePreference(store.profileStore().getString("key")) shouldBe true
        store.isProfilePreference(store.privateStore().getString("key")) shouldBe true
        store.isProfilePreference(store.appStateStore(2L).getString("key")) shouldBe true
        store.isProfilePreference(store.basePreferenceStore().getString("key")) shouldBe false
    }

    private fun store() = FileProfileStore(PreferenceFilesDirectory(directory.toOkioPath()))

    /** The stores write in the background, and the temporary directory can only be deleted once they have. */
    private fun FileProfileStore.writeOut(profileId: Long) {
        listOf(basePreferenceStore(), profileStore(profileId), appStateStore(profileId), privateStore(profileId))
            .forEach { (it as FilePreferenceStore).flush() shouldBe true }
    }
}
