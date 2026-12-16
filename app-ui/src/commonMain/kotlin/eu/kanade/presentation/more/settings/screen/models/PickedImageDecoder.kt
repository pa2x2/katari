package eu.kanade.presentation.more.settings.screen.models

import androidx.compose.ui.graphics.ImageBitmap
import app.katari.core.common.platform.PlatformFacility
import app.katari.model.image.ModelImage
import tachiyomi.domain.storage.DocumentUri

/** Decodes the picture the user picked to try a model feature's settings on, such as text recognition's. */
@PlatformFacility
fun interface PickedImageDecoder {
    /** The picked image, or null when it can't be read. Reads it on the calling thread. */
    fun decode(uri: DocumentUri): PickedImage?
}

/** A picked picture as a try-it screen draws it, and as models read it. */
class PickedImage(
    val preview: ImageBitmap,
    val pixels: ModelImage,
)
