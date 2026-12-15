package app.katari.enhancement.provider.anime4k.catalog

import app.katari.enhancement.api.preset.EnhancementOption
import app.katari.enhancement.api.preset.EnhancementOptionRow
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetChoice
import app.katari.enhancement.api.preset.EnhancementPresetGroup
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.PlayerShaderFile
import app.katari.enhancement.api.preset.PlayerShaders
import app.katari.enhancement.api.provider.EnhancementBuildAvailability
import app.katari.enhancement.api.provider.EnhancementProviderId
import app.katari.enhancement.api.provider.KnownEnhancementProvider
import tachiyomi.i18n.*

/** Every Anime4K mode at every strength, offered as one choice whose rows are the mode and the strength. */
internal object Anime4KCatalog {
    val provider = KnownEnhancementProvider(
        id = EnhancementProviderId("anime4k"),
        name = "Anime4K",
        description = "Shaders that restore lines and upscale anime as it plays.",
        processingLocation = "On this device's graphics chip, as the video plays.",
        buildAvailability = EnhancementBuildAvailability.Included,
        documentationUrl = "https://github.com/bloc97/Anime4K",
    )

    private val modes = Anime4KMode.entries.associateWith { EnhancementOption(it.id, it.label, it.description) }
    private val strengths = Anime4KStrength.entries.associateWith {
        EnhancementOption(it.letter.lowercase(), it.label, it.description)
    }
    private val modeRow = EnhancementOptionRow("mode", MR.strings.anime4k_mode, modes.values.toList())
    private val strengthRow = EnhancementOptionRow("strength", MR.strings.anime4k_strength, strengths.values.toList())

    private val group = EnhancementPresetGroup(
        id = "anime4k",
        name = MR.strings.anime4k_name,
        description = MR.strings.anime4k_description,
        rows = listOf(modeRow, strengthRow),
        firstPick = presetId(Anime4KMode.A, firstStrength),
    )

    val presets = Anime4KMode.entries.flatMap { mode ->
        Anime4KStrength.entries.map { strength ->
            val chain = anime4KChain(mode, strength)
            EnhancementPreset(
                id = presetId(mode, strength),
                provider = provider.id,
                naming = EnhancementPresetChoice(group, listOf(modes.getValue(mode), strengths.getValue(strength))),
                work = PlayerShaders(
                    chain.map { PlayerShaderFile.Downloaded(Anime4KArtifacts.shaders, it) },
                    passTextures = chain.maxOf(Anime4KArtifacts.passTextures::getValue),
                    madeForScale = mode.madeForScale,
                    lighter = lighter(mode, strength),
                ),
            )
        }
    }

    // A doubled mode costs about twice its single one, more than a strength step does, so it goes first (D025)
    private fun lighter(mode: Anime4KMode, strength: Anime4KStrength): EnhancementPresetId? =
        mode.single?.let { presetId(it, strength) } ?: strength.smaller?.let { presetId(mode, it) }

    private fun presetId(mode: Anime4KMode, strength: Anime4KStrength) =
        EnhancementPresetId("anime4k.${mode.id}-${strength.letter.lowercase()}")
}
