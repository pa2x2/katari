package app.katari.enhancement.provider.ondevice

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.enhancement.api.user.UserUpscalerFiles
import app.katari.enhancement.api.user.UserUpscalers
import app.katari.enhancement.provider.ondevice.catalog.OnDeviceEnhancementArtifacts
import app.katari.enhancement.provider.ondevice.catalog.OnDeviceEnhancementCatalog
import app.katari.enhancement.provider.ondevice.upscaler.NcnnUpscalerStep
import app.katari.enhancement.provider.ondevice.user.UserUpscalerDescriptions
import app.katari.enhancement.provider.ondevice.user.UserUpscalerLibrary
import app.katari.enhancement.provider.ondevice.user.UserUpscalerPackages
import app.katari.enhancement.spi.contribution.EnhancementProviderContribution
import app.katari.enhancement.spi.contribution.EnhancementProviderSource
import app.katari.model.builder.preparation.Waifu2xCunetPreparer
import app.katari.model.engine.nets.NcnnNets
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import tachiyomi.core.common.preference.InstalledProfilePreferenceOwner
import tachiyomi.core.common.preference.ProfilePreferenceOwnerId
import tachiyomi.core.common.preference.ProfilePreferenceOwnerInstaller
import java.io.File

@ContributesTo(AppScope::class)
@BindingContainer
object OnDeviceEnhancementBindings {
    @Provides
    @IntoSet
    fun provider(nets: NcnnNets): EnhancementProviderSource = EnhancementProviderSource(builtIn(nets))

    @Provides
    @IntoSet
    internal fun userProvider(library: UserUpscalerLibrary): EnhancementProviderSource =
        EnhancementProviderSource(library.contribution)

    @Provides
    @SingleIn(AppScope::class)
    internal fun userDescriptionsOwner(
        owners: ProfilePreferenceOwnerInstaller,
    ): InstalledProfilePreferenceOwner<UserUpscalerDescriptions> = owners.register(
        id = ProfilePreferenceOwnerId("user-upscalers"),
        keyPatterns = setOf(UserUpscalerDescriptions.KEYS),
        factory = ::UserUpscalerDescriptions,
    )

    @Provides
    @IntoSet
    internal fun userDescriptionsOwnerRegistration(
        owner: InstalledProfilePreferenceOwner<UserUpscalerDescriptions>,
    ): InstalledProfilePreferenceOwner<*> = owner

    @Provides
    @SingleIn(AppScope::class)
    internal fun userPackages(directories: AppPrivateDirectories): UserUpscalerPackages =
        UserUpscalerPackages(File(directories.noBackupFiles.toFile(), USER_MODELS_DIRECTORY))

    @Provides
    @SingleIn(AppScope::class)
    internal fun userLibrary(
        packages: UserUpscalerPackages,
        nets: NcnnNets,
        descriptions: InstalledProfilePreferenceOwner<UserUpscalerDescriptions>,
        @AppCoroutineScope scope: CoroutineScope,
    ): UserUpscalerLibrary = UserUpscalerLibrary(
        packages = packages,
        nets = nets,
        descriptions = descriptions.create(),
        scope = scope,
        ioDispatcher = Dispatchers.IO,
    )

    @Provides
    internal fun userUpscalers(library: UserUpscalerLibrary): UserUpscalers = library

    @Provides
    internal fun userUpscalerFiles(packages: UserUpscalerPackages): UserUpscalerFiles = packages

    private fun builtIn(nets: NcnnNets): EnhancementProviderContribution = EnhancementProviderContribution(
        provider = OnDeviceEnhancementCatalog.provider,
        steps = OnDeviceEnhancementCatalog.steps,
        implementations = listOf(
            NcnnUpscalerStep(
                catalogEntry = OnDeviceEnhancementCatalog.waifu2x,
                model = OnDeviceEnhancementArtifacts.waifu2xCunet,
                border = Waifu2xCunetPreparer.FORMAT.border,
                nets = nets,
            ),
            NcnnUpscalerStep(
                catalogEntry = OnDeviceEnhancementCatalog.nomosUni,
                model = OnDeviceEnhancementArtifacts.nomosUniCompact,
                // Nets built from checkpoints keep their input's size up to the scale.
                border = 0,
                nets = nets,
            ),
        ),
        presets = OnDeviceEnhancementCatalog.presets,
    )
}

private const val USER_MODELS_DIRECTORY = "user-upscalers"
