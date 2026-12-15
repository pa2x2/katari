package app.katari.image.enhancement.ui.status

import app.katari.image.enhancement.api.provider.ImageEnhancementDisclosure
import app.katari.image.enhancement.api.provider.KnownImageEnhancementProvider

/** What keeps images from enhancing with [provider] until the user acts. */
sealed interface ImageEnhancementHold {
    val provider: KnownImageEnhancementProvider

    /** Images go to the provider's server only once the user accepts [disclosure]. */
    data class Disclosure(
        override val provider: KnownImageEnhancementProvider,
        val disclosure: ImageEnhancementDisclosure,
    ) : ImageEnhancementHold

    /** The provider's server didn't answer. */
    data class Unreachable(override val provider: KnownImageEnhancementProvider) : ImageEnhancementHold
}
