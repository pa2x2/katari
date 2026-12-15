package app.katari.enhancement.api.preset

import app.katari.enhancement.api.provider.EnhancementProviderId

@JvmInline
value class EnhancementPresetId(
    val value: String,
) {
    init {
        require(ID_PATTERN.matches(value)) { "Invalid enhancement preset id: '$value'" }
    }

    private companion object {
        val ID_PATTERN = Regex("""[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*""")
    }
}

/**
 * What [provider] offers to choose: [naming] either names it or places it among the provider's presets offered
 * together as one choice, and [work] says what runs it.
 */
data class EnhancementPreset(
    val id: EnhancementPresetId,
    val provider: EnhancementProviderId,
    val naming: EnhancementPresetNaming,
    val work: EnhancementWork,
) {
    val choice: EnhancementPresetChoice? get() = naming as? EnhancementPresetChoice
}

sealed interface EnhancementPresetNaming

/** A preset offered on its own, under a name of its provider's, which may name what the user added. */
data class EnhancementPresetName(
    val displayName: String,
    val description: String,
) : EnhancementPresetNaming {
    init {
        require(displayName.isNotBlank())
        require(description.isNotBlank())
    }
}
