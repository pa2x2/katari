package app.katari.entry.interactions.reader.preparation

import app.katari.core.metro.StartupWarmup
import app.katari.entry.interactions.runtime.ReaderSettingsSurfaceCapabilities
import app.katari.entry.viewer.settings.shared.StandardReaderSharedSettingIds
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.InstalledProfilePreferenceOwner
import tachiyomi.core.common.preference.ProfilePreferenceKeyPattern
import tachiyomi.core.common.preference.ProfilePreferenceOwnerId
import tachiyomi.core.common.preference.ProfilePreferenceOwnerInstaller

@ContributesTo(AppScope::class)
@BindingContainer
object ReaderChapterPreparationBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun preferencesOwner(
        owners: ProfilePreferenceOwnerInstaller,
        surfaceCapabilities: Set<ReaderSettingsSurfaceCapabilities>,
    ): InstalledProfilePreferenceOwner<ReaderChapterPreparationPreferences> {
        val surfacesOnByDefault = surfaceCapabilities
            .filter { StandardReaderSharedSettingIds.NextChapterPreparation in it.sharedSettingsOnByDefault }
            .mapTo(mutableSetOf(), ReaderSettingsSurfaceCapabilities::surfaceId)
        return owners.register(
            id = ProfilePreferenceOwnerId("entry-interactions.reader.chapter-preparation"),
            keyPatterns = setOf(
                ProfilePreferenceKeyPattern.Prefix(ReaderChapterPreparationPreferences.SURFACE_KEY_PREFIX),
            ),
            factory = { store -> ReaderChapterPreparationPreferences(store, surfacesOnByDefault) },
        )
    }

    @Provides
    @IntoSet
    fun preferencesOwnerRegistration(
        owner: InstalledProfilePreferenceOwner<ReaderChapterPreparationPreferences>,
    ): InstalledProfilePreferenceOwner<*> = owner

    @Provides
    @SingleIn(AppScope::class)
    fun preferences(
        owner: InstalledProfilePreferenceOwner<ReaderChapterPreparationPreferences>,
    ): ReaderChapterPreparationPreferences = owner.create()

    @Provides
    @SingleIn(AppScope::class)
    fun settingsProvider(
        preferences: ReaderChapterPreparationPreferences,
        surfaceCapabilities: Set<ReaderSettingsSurfaceCapabilities>,
    ): ReaderChapterPreparationSettingsProvider = ReaderChapterPreparationSettingsProvider(
        preferences = preferences,
        potentialCapabilitiesBySettingsSurface = surfaceCapabilities
            .groupBy({ it.surfaceId }, { it.capabilities })
            .mapValues { (_, capabilitySets) -> capabilitySets.flatten().toSet() },
    )

    // The provider completes the legacy chapter preparation migration when it is created, which has to happen
    // before a reader reads the per-surface preferences.
    @Provides
    @IntoSet
    fun settingsProviderWarmup(provider: () -> ReaderChapterPreparationSettingsProvider): StartupWarmup =
        StartupWarmup { val _ = provider() }
}
