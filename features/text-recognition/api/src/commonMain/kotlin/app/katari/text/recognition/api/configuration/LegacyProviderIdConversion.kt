package app.katari.text.recognition.api.configuration

import tachiyomi.core.common.preference.PreferenceStore

/**
 * Renames the on-device provider's IDs from the engine it once ran on to its open models, in a profile's provider and
 * override selections. Upgrades run it once; restores run it too, since backups and synced devices from before the
 * rename still carry the old IDs.
 */
object LegacyProviderIdConversion {
    private const val LEGACY_PROVIDER = "onnx"
    private const val LEGACY_PREFIX = "$LEGACY_PROVIDER."
    private const val PROVIDER = "open-models"

    fun convert(store: PreferenceStore) {
        val provider = store.getString(TextRecognitionPreferenceKeys.PROVIDER, "")
        if (provider.get() == LEGACY_PROVIDER) provider.set(PROVIDER)
        store.getStringSet(TextRecognitionPreferenceKeys.OVERRIDE_LANGUAGES, emptySet()).get().forEach { language ->
            val selection = store.getString(TextRecognitionPreferenceKeys.SELECTION.key(language), "")
            // A selection is its kind followed by one or two IDs, each after a colon.
            val parts = selection.get().split(':')
            val renamed = listOf(parts.first()) + parts.drop(1).map(::renamed)
            if (renamed != parts) selection.set(renamed.joinToString(":"))
        }
    }

    fun isLegacy(id: String): Boolean = id.startsWith(LEGACY_PREFIX)

    private fun renamed(id: String): String = if (isLegacy(id)) "$PROVIDER." + id.removePrefix(LEGACY_PREFIX) else id
}
