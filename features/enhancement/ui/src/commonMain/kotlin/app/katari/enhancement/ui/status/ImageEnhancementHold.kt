package app.katari.enhancement.ui.status

import app.katari.enhancement.api.provider.EnhancementDisclosure
import app.katari.enhancement.api.provider.KnownEnhancementProvider

/** What keeps images from enhancing with [provider] until the user acts. */
sealed interface ImageEnhancementHold {
    val provider: KnownEnhancementProvider

    /** Images go to the provider's server only once the user accepts [disclosure]. */
    data class Disclosure(
        override val provider: KnownEnhancementProvider,
        val disclosure: EnhancementDisclosure,
    ) : ImageEnhancementHold

    /** The provider's server didn't answer. */
    data class Unreachable(override val provider: KnownEnhancementProvider) : ImageEnhancementHold
}
