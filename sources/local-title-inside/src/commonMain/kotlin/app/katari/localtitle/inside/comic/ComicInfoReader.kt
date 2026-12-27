package app.katari.localtitle.inside.comic

import nl.adaptivity.xmlutil.XmlReader
import nl.adaptivity.xmlutil.serialization.XML
import tachiyomi.core.metadata.comicinfo.ComicInfo
import java.io.InputStream

object ComicInfoReader {
    private val xml = XML.v1 {
        policy { ignoreUnknownChildren() }
    }

    /** Reads [stream] to its end and closes it. */
    fun read(stream: InputStream): ComicInfo =
        stream.use { input -> comicInfoXmlReader(input).use { xml.decodeFromReader<ComicInfo>(it) } }
}
