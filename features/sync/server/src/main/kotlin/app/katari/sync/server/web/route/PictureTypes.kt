package app.katari.sync.server.web.route

import io.ktor.http.ContentType
import java.nio.file.Path
import kotlin.io.path.inputStream

internal fun pictureTypeOf(path: Path): ContentType? =
    pictureTypeOf(path.inputStream().use { it.readNBytes(START_BYTES) })

/**
 * What kind of picture [bytes] are by how they start; null for anything else, above all a page or an SVG, which could
 * run a script as the server's own if a browser opened it.
 */
internal fun pictureTypeOf(bytes: ByteArray): ContentType? {
    val start = String(bytes, 0, minOf(bytes.size, START_BYTES), Charsets.ISO_8859_1)
    return when {
        start.startsWith("\u00FF\u00D8\u00FF") -> ContentType.Image.JPEG
        start.startsWith("\u0089PNG\r\n\u001A\n") -> ContentType.Image.PNG
        start.startsWith("GIF8") -> ContentType.Image.GIF
        start.startsWith("RIFF") && start.startsWith("WEBP", startIndex = 8) -> ContentType("image", "webp")
        start.startsWith("ftypavi", startIndex = 4) -> ContentType("image", "avif")
        else -> null
    }
}

private const val START_BYTES = 12
