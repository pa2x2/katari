package app.katari.sync.ui.arrival.change.named

import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.ui.preset.displayName
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** A viewer's upscaling, told by the preset's name. */
internal fun upscalingSetting(
    preference: (PreferenceStore) -> Preference<String>,
    enhancement: EnhancementCatalog,
): NamedSetting = valueSetting(MR.strings.pref_image_upscaling, preference) { id ->
    // A preset of a provider this build lacks is named by its id, as nothing here knows its name
    if (id.isEmpty()) {
        stringResource(MR.strings.off)
    } else {
        enhancement.presets.value.firstOrNull { it.id.value == id }?.displayName()
            ?: runCatching { EnhancementPresetId(id) }.getOrNull()?.let(enhancement::serverUpscaler)?.name
            ?: id
    }
}
