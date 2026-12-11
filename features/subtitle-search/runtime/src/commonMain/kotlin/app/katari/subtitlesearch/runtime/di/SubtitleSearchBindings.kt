package app.katari.subtitlesearch.runtime.di

import app.katari.core.platform.locale.AppLocaleStore
import app.katari.subtitlesearch.api.SubtitleSearch
import app.katari.subtitlesearch.api.preference.SubtitleSearchPreferences
import app.katari.subtitlesearch.runtime.DefaultSubtitleSearch
import app.katari.subtitlesearch.runtime.registry.SubtitleProviderRegistry
import app.katari.subtitlesearch.spi.SubtitleProviderContribution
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
object SubtitleSearchBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun preferencesOwner(
        owners: ProfilePreferenceOwnerInstaller,
    ): InstalledProfilePreferenceOwner<SubtitleSearchPreferences> = owners.register(
        id = ProfilePreferenceOwnerId("subtitle-search"),
        factory = ::SubtitleSearchPreferences,
    )

    @Provides
    @IntoSet
    fun preferencesOwnerRegistration(
        owner: InstalledProfilePreferenceOwner<SubtitleSearchPreferences>,
    ): InstalledProfilePreferenceOwner<*> = owner

    @Provides
    @SingleIn(AppScope::class)
    fun search(
        providers: Set<SubtitleProviderContribution>,
        owner: InstalledProfilePreferenceOwner<SubtitleSearchPreferences>,
        appLocale: AppLocaleStore,
    ): SubtitleSearch = DefaultSubtitleSearch(
        registry = SubtitleProviderRegistry(providers),
        preferences = owner.create(),
        appLocale = appLocale,
    )
}
