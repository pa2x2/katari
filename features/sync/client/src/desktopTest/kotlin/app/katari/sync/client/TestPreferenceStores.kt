package app.katari.sync.client

import app.katari.extension.runtime.jvm.preferences.SharedPreferencesDirectory
import app.katari.profiles.core.FileProfileStore
import app.katari.profiles.core.ProfileDatabase
import app.katari.profiles.sourcepreferences.SourcePreferenceFileStore
import app.katari.profiles.sourcepreferences.SourcePreferenceFiles
import app.katari.sync.client.setting.apply.StoreSettingWrites
import app.katari.sync.client.setting.read.StoreSettingReads
import kotlinx.coroutines.CoroutineScope
import okio.Path.Companion.toOkioPath
import tachiyomi.core.common.preference.PreferenceFilesDirectory
import tachiyomi.core.common.preference.ProfilePreferenceOwnerId
import tachiyomi.core.common.preference.ProfilePreferenceOwnerInstaller
import tachiyomi.core.common.preference.ProfilePreferenceOwnerRegistry
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.source.identity.SourceIdentityRepositoryImpl
import tachiyomi.domain.library.service.LibraryPreferences
import java.io.File
import java.util.concurrent.Executor

/**
 * One device's preferences in files under [directory], as the desktop keeps them: the shared store, a store per
 * profile, and source settings by Android's file names, with the files sources had before profiles in `legacy`. The
 * library's preferences are registered as a profile's, as the app registers them.
 */
internal class TestPreferenceStores(directory: File, handler: DatabaseHandler, scope: CoroutineScope) {
    val profiles = FileProfileStore(PreferenceFilesDirectory(directory.resolve("profiles").toOkioPath()))
    val legacySourceFiles = SharedPreferencesDirectory(directory.resolve("legacy").toPath(), Executor(Runnable::run))
    val sourceFiles = SourcePreferenceFiles(
        fileStore = LegacyAwareSourceFileStore(
            SharedPreferencesDirectory(directory.resolve("sources").toPath(), Executor(Runnable::run)),
            legacySourceFiles,
        ),
        profileStore = profiles,
        profileDatabase = ProfileDatabase(handler),
        identities = SourceIdentityRepositoryImpl(handler),
        scope = scope,
    )
    private val owners = ProfilePreferenceOwnerRegistry().apply {
        ProfilePreferenceOwnerInstaller(this) { profiles.profileStore() }
            .register(ProfilePreferenceOwnerId("app.library")) {
                LibraryPreferences(it)
            }
    }
    val reads = StoreSettingReads(profiles, sourceFiles, owners)
    val writes = StoreSettingWrites(profiles, sourceFiles)
}

private class LegacyAwareSourceFileStore(
    private val files: SharedPreferencesDirectory,
    private val legacy: SharedPreferencesDirectory,
) : SourcePreferenceFileStore {
    override fun open(name: String) = files.open(name)

    override fun names() = files.names()

    override fun delete(name: String) {
        val _ = files.delete(name)
    }

    override fun hasLegacyFile(name: String) = name in legacy.names()

    override fun openLegacyFile(name: String) = legacy.open(name)

    override fun deleteLegacyFile(name: String) {
        val _ = legacy.delete(name)
    }
}
