package app.katari.image.enhancement.spi.contribution

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A provider's [ImageEnhancementProviderContribution] as it is now. Most providers' never changes; one whose models the
 * user adds and removes publishes each change.
 */
class ImageEnhancementProviderSource(
    val contribution: StateFlow<ImageEnhancementProviderContribution>,
) {
    constructor(fixed: ImageEnhancementProviderContribution) : this(MutableStateFlow(fixed))
}
