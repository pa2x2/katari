package app.katari.localtitle.inside.comic

import nl.adaptivity.xmlutil.ExperimentalXmlUtilApi
import nl.adaptivity.xmlutil.serialization.FormatCache
import nl.adaptivity.xmlutil.serialization.XML
import tachiyomi.core.metadata.comicinfo.ComicInfo
import java.io.InputStream

object ComicInfoReader {
    @OptIn(ExperimentalXmlUtilApi::class)
    private val xml = XML.v1 {
        policy {
            ignoreUnknownChildren()
            // With the usual cache, reading now and then fails where several threads read documents at once
            formatCache = FormatCache.Dummy
        }
    }

    /** Reads [stream] to its end and closes it. */
    fun read(stream: InputStream): ComicInfo =
        stream.use { input -> comicInfoXmlReader(input).use { xml.decodeFromReader<ComicInfo>(it) } }
}
