package app.katari.enhancement.spi.contribution

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A provider's [EnhancementProviderContribution] as it is now. Most providers' never changes; one whose models the
 * user adds and removes publishes each change.
 */
class EnhancementProviderSource(
    val contribution: StateFlow<EnhancementProviderContribution>,
) {
    constructor(fixed: EnhancementProviderContribution) : this(MutableStateFlow(fixed))
}
