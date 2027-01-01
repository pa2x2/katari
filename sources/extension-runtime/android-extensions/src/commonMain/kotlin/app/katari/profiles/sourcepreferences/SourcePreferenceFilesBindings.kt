package app.katari.profiles.sourcepreferences

import app.katari.core.metro.AppCoroutineScope
import app.katari.profiles.core.ProfileDatabase
import app.katari.profiles.core.ProfileStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import tachiyomi.domain.source.identity.SourceIdentityRepository

@ContributesTo(AppScope::class)
@BindingContainer
interface SourcePreferenceFilesBindings {
    @Binds
    val SourcePreferenceFiles.sourceSettings: SourceSettings

    companion object {
        @Provides
        @SingleIn(AppScope::class)
        fun sourcePreferenceFiles(
            fileStore: SourcePreferenceFileStore,
            profileStore: ProfileStore,
            profileDatabase: ProfileDatabase,
            identities: SourceIdentityRepository,
            @AppCoroutineScope appScope: CoroutineScope,
        ): SourcePreferenceFiles = SourcePreferenceFiles(fileStore, profileStore, profileDatabase, identities, appScope)
    }
}
