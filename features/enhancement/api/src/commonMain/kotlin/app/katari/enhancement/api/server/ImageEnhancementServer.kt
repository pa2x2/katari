package app.katari.enhancement.api.server

import app.katari.enhancement.api.provider.KnownEnhancementProvider

/**
 * A server of the user's own that [provider] enhances images on. Each device sets up its own, so [connection] is null
 * on a device where it isn't set up.
 */
data class ImageEnhancementServer(
    val provider: KnownEnhancementProvider,
    val connection: ImageEnhancementServerConnection?,
)

/**
 * @property address where the server is, as the user would recognise it.
 * @property onThisDevice whether the server runs on this device, which it reaches without a network.
 * @property tested whether it passed the connection test when it was saved.
 */
data class ImageEnhancementServerConnection(
    val address: String,
    val onThisDevice: Boolean,
    val tested: Boolean,
)

/** The upscaler [name] on [provider]'s server, which a setting can pick on a device where that server isn't set up. */
data class ImageEnhancementServerUpscaler(
    val provider: KnownEnhancementProvider,
    val name: String,
)
