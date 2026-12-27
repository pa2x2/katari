package tachiyomi.source.local.book

import app.katari.core.image.encode.writeLossy
import app.katari.core.pdf.PdfDocument
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.inside.OpenChapter
import java.io.ByteArrayOutputStream

/** In pixels, enough for a cover across a phone's screen. */
private const val COVER_MAX_SIDE = 1_440
private const val COVER_QUALITY = 90

private val FILE_NAME = Regex("""\.\p{Alnum}{2,4}$""")

internal class LocalPdf(private val pdf: PdfDocument) : OpenChapter, AutoCloseable by pdf {
    override fun cover(): ByteArray? = pdf.pageImage(0, COVER_MAX_SIDE)?.let { page ->
        ByteArrayOutputStream()
            .also { writeLossy(page.width, page.height, page.argb, COVER_QUALITY, it) }
            .toByteArray()
    }

    override fun titleInside() =
        LocalTitleDetails(author = pdf.author, description = pdf.subject, language = pdf.language)

    override fun chapterInside(): ChapterInside? = pdf.title
        // Office programs put the name of the document it was printed from there, such as "Microsoft Word - draft2.docx"
        ?.takeUnless(FILE_NAME::containsMatchIn)
        ?.let { ChapterInside(name = it) }
}
