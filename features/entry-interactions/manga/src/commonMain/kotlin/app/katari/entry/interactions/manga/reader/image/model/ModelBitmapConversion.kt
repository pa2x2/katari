package app.katari.entry.interactions.manga.reader.image.model

import app.katari.core.image.PlatformBitmap
import app.katari.model.image.ModelBitmap

/** The decoded region as models read it; this bitmap is not used afterwards. */
internal expect fun PlatformBitmap.toModelBitmap(): ModelBitmap
