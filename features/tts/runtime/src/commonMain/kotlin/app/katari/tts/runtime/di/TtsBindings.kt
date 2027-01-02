package app.katari.tts.runtime.di

import app.katari.core.platform.audio.AudioFocus
import app.katari.core.platform.audio.FocusedSound
import app.katari.language.api.identification.TextLanguageDetector
import app.katari.tts.api.TtsFeature
import app.katari.tts.api.host.TtsHostActions
import app.katari.tts.runtime.feature.DefaultTtsFeature
import app.katari.tts.runtime.host.DefaultTtsHostActions
import app.katari.tts.runtime.preference.ProfileTtsPreferences
import app.katari.tts.runtime.registry.DefaultTtsEngineRegistry
import app.katari.tts.spi.contribution.TtsEngineContribution
import app.katari.tts.spi.contribution.TtsProviderContribution
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import tachiyomi.core.common.preference.InstalledProfilePreferenceOwner
import tachiyomi.core.common.preference.ProfilePreferenceOwnerId
import tachiyomi.core.common.preference.ProfilePreferenceOwnerInstaller

@ContributesTo(AppScope::class)
interface TtsContributionMultibindings {
    /** Providers and their engines come from provider modules, and a build may include none. */
    @Multibinds(allowEmpty = true)
    fun ttsProviders(): Set<TtsProviderContribution>

    @Multibinds(allowEmpty = true)
    fun ttsEngines(): Set<TtsEngineContribution>
}

@ContributesTo(AppScope::class)
@BindingContainer
object TtsBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun registry(
        providers: Set<TtsProviderContribution>,
        engines: Set<TtsEngineContribution>,
    ): DefaultTtsEngineRegistry = DefaultTtsEngineRegistry(providers.toList(), engines.toList())

    @Provides
    @SingleIn(AppScope::class)
    fun preferencesOwner(
        owners: ProfilePreferenceOwnerInstaller,
        registry: DefaultTtsEngineRegistry,
    ): InstalledProfilePreferenceOwner<ProfileTtsPreferences> {
        val defaultEngine = registry.engines.firstOrNull()?.catalogEntry?.id
        return owners.register(
            id = ProfilePreferenceOwnerId("tts"),
            keyPatterns = setOf(ProfileTtsPreferences.VOICE_KEY_FAMILY),
            factory = { store -> ProfileTtsPreferences(store, defaultEngine) },
        )
    }

    @Provides
    @IntoSet
    fun preferencesOwnerRegistration(
        owner: InstalledProfilePreferenceOwner<ProfileTtsPreferences>,
    ): InstalledProfilePreferenceOwner<*> = owner

    @Provides
    @SingleIn(AppScope::class)
    fun preferences(owner: InstalledProfilePreferenceOwner<ProfileTtsPreferences>): ProfileTtsPreferences =
        owner.create()

    @Provides
    @SingleIn(AppScope::class)
    internal fun feature(
        registry: DefaultTtsEngineRegistry,
        preferences: ProfileTtsPreferences,
        textLanguageDetectors: Set<TextLanguageDetector>,
        audioFocus: AudioFocus? = null,
    ): TtsFeature = DefaultTtsFeature(
        engineRegistry = registry,
        knownEngineCatalog = registry,
        textLanguageDetectors = textLanguageDetectors.toList(),
        preferences = preferences,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        audioFocus = audioFocus?.of(FocusedSound.Speech),
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun hostActions(
        preferences: ProfileTtsPreferences,
        registry: DefaultTtsEngineRegistry,
    ): TtsHostActions = DefaultTtsHostActions(
        isOffered = registry.providers.isNotEmpty(),
        preferences = preferences,
        engineRegistry = registry,
        catalog = registry,
        setupRegistry = registry,
    )
}
