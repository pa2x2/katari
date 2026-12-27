package app.katari.sync.server.web.route

import io.ktor.http.ContentType
import java.nio.file.Path
import kotlin.io.path.inputStream

/**
 * What kind of picture the file at [path] is by how it starts; null for anything else, above all a page or an SVG,
 * which could run a script as the server's own if a browser opened it.
 */
internal fun pictureTypeOf(path: Path): ContentType? {
    val start = path.inputStream().use { it.readNBytes(START_BYTES) }.toString(Charsets.ISO_8859_1)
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
