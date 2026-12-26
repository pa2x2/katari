package tachiyomi.source.local.comic

import nl.adaptivity.xmlutil.serialization.XML
import tachiyomi.core.metadata.comicinfo.ComicInfo
import tachiyomi.source.local.metadata.comicInfoXmlReader
import java.io.InputStream

internal class ComicInfoReader(private val xml: XML) {
    /** Reads [stream] to its end and closes it. */
    fun read(stream: InputStream): ComicInfo =
        stream.use { input -> comicInfoXmlReader(input).use { xml.decodeFromReader<ComicInfo>(it) } }
}
