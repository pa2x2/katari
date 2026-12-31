package app.katari.enhancement.api.provider

import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.StringDesc

@JvmInline
value class EnhancementProviderId(
    val value: String,
) {
    init {
        require(ID_PATTERN.matches(value)) { "Invalid enhancement provider id: '$value'" }
    }

    private companion object {
        val ID_PATTERN = Regex("""[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*""")
    }
}

/**
 * An enhancement engine the user can choose: the owner of a set of steps and the presets that combine them. A provider
 * stays in the catalog of builds that exclude it, so hosts can explain why it cannot be chosen.
 *
 * @property usesNetwork whether enhancing sends images over the network, which background work can hold for Wi-Fi.
 */
data class KnownEnhancementProvider(
    val id: EnhancementProviderId,
    val name: StringDesc,
    val buildAvailability: EnhancementBuildAvailability,
    val usesNetwork: Boolean = false,
    val documentationUrl: String? = null,
) {
    init {
        require(documentationUrl == null || documentationUrl.isNotBlank())
    }
}

sealed interface EnhancementBuildAvailability {
    data object Included : EnhancementBuildAvailability

    data class NotIncluded(
        val reason: StringResource,
    ) : EnhancementBuildAvailability
}

/** What the user must accept before [provider] receives images, as translation's providers ask before text leaves. */
data class EnhancementDisclosure(
    val provider: EnhancementProviderId,
    val title: StringDesc,
    val message: StringDesc,
)
