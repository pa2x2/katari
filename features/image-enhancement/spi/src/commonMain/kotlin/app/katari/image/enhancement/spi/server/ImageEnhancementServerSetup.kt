package app.katari.image.enhancement.spi.server

import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.server.ImageEnhancementServerConnection
import kotlinx.coroutines.flow.Flow

/** How a provider that enhances on a server of the user's own is connected to it on this device. */
interface ImageEnhancementServerSetup {
    /** The connection now and after each time it is saved; null while the server isn't set up on this device. */
    val connection: Flow<ImageEnhancementServerConnection?>

    /** Opens the provider's setup screen, over whatever asked for it. */
    suspend fun open()

    /** Records that the user accepted what the provider discloses about sending images to the server. */
    suspend fun acknowledge()

    /** Asks the server again for what it offers, which changes the provider's presets. */
    suspend fun refresh()

    /** The name of the server's upscaler that [preset] picks, read from the id alone; null when it isn't one. */
    fun upscalerName(preset: ImageEnhancementPresetId): String?
}
