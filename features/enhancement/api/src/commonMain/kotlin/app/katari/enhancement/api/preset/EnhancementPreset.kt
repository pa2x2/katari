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
 * What [provider] offers to choose: [work] says what runs it, and [choice] places it among the provider's other
 * presets when they are offered together as one choice.
 */
data class EnhancementPreset(
    val id: EnhancementPresetId,
    val provider: EnhancementProviderId,
    val displayName: String,
    val description: String,
    val work: EnhancementWork,
    val choice: EnhancementPresetChoice? = null,
) {
    init {
        require(displayName.isNotBlank())
        require(description.isNotBlank())
    }
}
