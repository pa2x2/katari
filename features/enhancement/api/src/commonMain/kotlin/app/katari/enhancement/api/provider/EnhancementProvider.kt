package app.katari.enhancement.api.provider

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
    val name: String,
    val description: String,
    val processingLocation: String,
    val buildAvailability: EnhancementBuildAvailability,
    val usesNetwork: Boolean = false,
    val documentationUrl: String? = null,
) {
    init {
        require(name.isNotBlank())
        require(description.isNotBlank())
        require(processingLocation.isNotBlank())
        require(documentationUrl == null || documentationUrl.isNotBlank())
    }
}

sealed interface EnhancementBuildAvailability {
    data object Included : EnhancementBuildAvailability

    data class NotIncluded(
        val reason: String,
    ) : EnhancementBuildAvailability {
        init {
            require(reason.isNotBlank())
        }
    }
}

/** What the user must accept before [provider] receives images, as translation's providers ask before text leaves. */
data class EnhancementDisclosure(
    val provider: EnhancementProviderId,
    val title: String,
    val message: String,
    val confirmationLabel: String,
    val documentationUrl: String? = null,
) {
    init {
        require(title.isNotBlank())
        require(message.isNotBlank())
        require(confirmationLabel.isNotBlank())
        require(documentationUrl == null || documentationUrl.isNotBlank())
    }
}
