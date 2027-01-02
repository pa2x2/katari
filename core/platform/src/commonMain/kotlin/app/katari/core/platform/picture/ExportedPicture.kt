package app.katari.core.platform.picture

import okio.Source

/**
 * A picture on its way out of the app: the encoded bytes of an image file, which [open] opens each time they are read,
 * under [name], which has no extension, as the bytes tell the file's type.
 */
class ExportedPicture(val name: String, val open: () -> Source)
