package app.katari.image.enhancement.api.provider

@JvmInline
value class ImageEnhancementProviderId(
    val value: String,
) {
    init {
        require(ID_PATTERN.matches(value)) { "Invalid image enhancement provider id: '$value'" }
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
data class KnownImageEnhancementProvider(
    val id: ImageEnhancementProviderId,
    val name: String,
    val description: String,
    val processingLocation: String,
    val buildAvailability: ImageEnhancementBuildAvailability,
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

sealed interface ImageEnhancementBuildAvailability {
    data object Included : ImageEnhancementBuildAvailability

    data class NotIncluded(
        val reason: String,
    ) : ImageEnhancementBuildAvailability {
        init {
            require(reason.isNotBlank())
        }
    }
}

/** What the user must accept before [provider] receives images, as translation's providers ask before text leaves. */
data class ImageEnhancementDisclosure(
    val provider: ImageEnhancementProviderId,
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
