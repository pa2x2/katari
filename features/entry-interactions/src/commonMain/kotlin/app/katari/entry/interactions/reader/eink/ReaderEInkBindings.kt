package app.katari.entry.interactions.reader.eink

import app.katari.entry.interactions.runtime.ReaderSettingsSurfaceCapabilities
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingsProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.InstalledProfilePreferenceOwner
import tachiyomi.core.common.preference.ProfilePreferenceOwnerId
import tachiyomi.core.common.preference.ProfilePreferenceOwnerInstaller

@ContributesTo(AppScope::class)
@BindingContainer
object ReaderEInkBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun preferencesOwner(
        owners: ProfilePreferenceOwnerInstaller,
    ): InstalledProfilePreferenceOwner<ReaderEInkPreferences> = owners.register(
        id = ProfilePreferenceOwnerId("entry-interactions.reader.eink"),
        factory = ::ReaderEInkPreferences,
    )

    @Provides
    @IntoSet
    fun preferencesOwnerRegistration(
        owner: InstalledProfilePreferenceOwner<ReaderEInkPreferences>,
    ): InstalledProfilePreferenceOwner<*> = owner

    @Provides
    @SingleIn(AppScope::class)
    fun preferences(owner: InstalledProfilePreferenceOwner<ReaderEInkPreferences>): ReaderEInkPreferences =
        owner.create()

    @Provides
    @IntoSet
    fun settingsProvider(
        preferences: ReaderEInkPreferences,
        surfaceCapabilities: Set<ReaderSettingsSurfaceCapabilities>,
        panel: EInkPanel? = null,
    ): ReaderSharedSettingsProvider = ReaderEInkSettingsProvider(
        preferences = preferences,
        panel = panel,
        potentialCapabilities = surfaceCapabilities.flatMapTo(mutableSetOf()) { it.capabilities },
    )
}
