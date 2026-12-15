package app.katari.image.enhancement.provider.ondevice.user

import app.katari.image.enhancement.api.user.UserUpscalerDescription
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.ProfilePreferenceKeyPattern

/**
 * One profile's descriptions of the models it added, under each model's key. They sync with the profile's settings and
 * stay when a model is removed, as series still pick it and a device that doesn't sync models may still have it.
 */
internal class UserUpscalerDescriptions(private val preferenceStore: PreferenceStore) {
    private val descriptions = mutableMapOf<String, Preference<UserUpscalerDescription?>>()

    fun of(key: String): Preference<UserUpscalerDescription?> = synchronized(descriptions) {
        descriptions.getOrPut(key) {
            preferenceStore.getObjectFromString(
                key = KEYS.key(key),
                defaultValue = null,
                serializer = { description ->
                    description?.let { json.encodeToString(UserUpscalerDescription.serializer(), it) }.orEmpty()
                },
                deserializer = { value ->
                    runCatching { json.decodeFromString(UserUpscalerDescription.serializer(), value) }.getOrNull()
                },
            )
        }
    }

    companion object {
        val KEYS = ProfilePreferenceKeyPattern.Prefix("image_enhancement_user_model_")
        private val json = Json { ignoreUnknownKeys = true }
    }
}
