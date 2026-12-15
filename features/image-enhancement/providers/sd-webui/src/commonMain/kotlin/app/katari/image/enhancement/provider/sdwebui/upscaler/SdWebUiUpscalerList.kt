package app.katari.image.enhancement.provider.sdwebui.upscaler

import app.katari.image.enhancement.provider.sdwebui.protocol.SdWebUiUpscaler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.PreferenceStore

/**
 * The upscalers the server listed when it was last asked, kept on this device so that its choices stay while the
 * server is off.
 */
internal class SdWebUiUpscalerList(store: PreferenceStore, scope: CoroutineScope) {
    private val saved = store.getObjectFromString(
        key = KEY,
        defaultValue = emptyList(),
        serializer = { JSON.encodeToString(SERIALIZER, it) },
        deserializer = { text ->
            try {
                JSON.decodeFromString(SERIALIZER, text)
            } catch (_: SerializationException) {
                emptyList()
            }
        },
    )

    val upscalers: StateFlow<List<SdWebUiUpscaler>> = saved.stateIn(scope)

    fun replace(upscalers: List<SdWebUiUpscaler>) = saved.set(upscalers)

    private companion object {
        const val KEY = "sd-webui-upscalers"
        val SERIALIZER = ListSerializer(SdWebUiUpscaler.serializer())
        val JSON = Json { ignoreUnknownKeys = true }
    }
}
