package app.katari.image.enhancement.api.result

import java.io.InputStream
import java.io.OutputStream

/**
 * Enhanced images a caller keeps where it chooses, such as beside the downloaded chapter whose pages they enhance,
 * where the shared cache's evictions don't reach them. Each image is one file, named by the run that made it.
 */
interface KeptEnhancedImages {
    /** The file named [name] from its start, or null when there is none. */
    fun open(name: String): InputStream?

    /** Stores the file named [name] that [write] writes, replacing any; nothing is stored when [write] fails. */
    fun write(name: String, write: (OutputStream) -> Unit)
}
