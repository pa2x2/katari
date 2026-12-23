package tachiyomi.domain.library.service

import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

class DuplicatePreferences(
    preferenceStore: PreferenceStore,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    /** Whether titles are compared by their descriptions and authors too, not only by their names. */
    val extendedDuplicateDetectionEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        key = EXTENDED_DUPLICATE_DETECTION_ENABLED_KEY,
        defaultValue = false,
    )

    val titleExclusionPatterns: Preference<List<String>> = preferenceStore.getObjectFromString(
        key = TITLE_EXCLUSION_PATTERNS_KEY,
        defaultValue = DuplicateTitleExclusions.defaultPatterns,
        serializer = { value -> json.encodeToString(value) },
        deserializer = { value ->
            DuplicateTitleExclusions.sanitizePatterns(json.decodeFromString<List<String>>(value))
        },
    )

    companion object {
        private const val EXTENDED_DUPLICATE_DETECTION_ENABLED_KEY = "extended_duplicate_detection_enabled"
        const val TITLE_EXCLUSION_PATTERNS_KEY = "extended_duplicate_detection_title_exclusion_patterns"

        val profileKeys = setOf(
            EXTENDED_DUPLICATE_DETECTION_ENABLED_KEY,
            TITLE_EXCLUSION_PATTERNS_KEY,
        )
    }
}
