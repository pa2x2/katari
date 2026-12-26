package tachiyomi.source.local.book

import app.katari.core.image.encode.writeLossy
import app.katari.core.pdf.PdfDocument
import tachiyomi.source.local.LocalEntryMetadata
import java.io.ByteArrayOutputStream

/** In pixels, enough for a cover across a phone's screen. */
private const val COVER_MAX_SIDE = 1_440
private const val COVER_QUALITY = 90

private val FILE_NAME = Regex("""\.\p{Alnum}{2,4}$""")

internal class LocalPdf(private val pdf: PdfDocument) : LocalBookFile, AutoCloseable by pdf {
    // Office programs put the name of the document it was printed from there, such as "Microsoft Word - draft2.docx"
    override val title: String? get() = pdf.title?.takeUnless(FILE_NAME::containsMatchIn)

    override fun cover(): ByteArray? = pdf.pageImage(0, COVER_MAX_SIDE)?.let { page ->
        ByteArrayOutputStream()
            .also { writeLossy(page.width, page.height, page.argb, COVER_QUALITY, it) }
            .toByteArray()
    }

    override fun fillMetadata(entry: LocalEntryMetadata) {
        pdf.author?.let { entry.author = it }
        pdf.subject?.let { entry.description = it }
        pdf.language?.let { entry.language = it }
    }
}
