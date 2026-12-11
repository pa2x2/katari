package app.katari.language.api.preference

import app.katari.language.api.tag.LanguageTag
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/** Languages as stores keep them, in order and each once: their tags, comma-separated. */
fun PreferenceStore.getLanguageTags(key: String): Preference<List<LanguageTag>> = getObjectFromString(
    key = key,
    defaultValue = emptyList(),
    serializer = { languages -> languages.joinToString(LANGUAGE_SEPARATOR) { it.value } },
    deserializer = { raw -> raw.split(LANGUAGE_SEPARATOR).mapNotNull(LanguageTag::parse).distinct() },
)

private const val LANGUAGE_SEPARATOR = ","
