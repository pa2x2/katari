package app.katari.core.pdf

import app.katari.core.pdf.page.PdfArea
import app.katari.core.pdf.page.PdfLinkDestination
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Reads through the real PDFium, whose updates may move what it reports without anything failing to compile. */
class PdfDocumentTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a page shown turned is read the way it is shown`() {
        val file = directory.resolve("turned.pdf").apply { writeBytes(turnedPdf()) }
        PdfDocument.open(file).use { pdf ->
            assertEquals(2, pdf.pageCount)
            val page = assertNotNull(pdf.page(0))
            assertEquals(300f to 200f, page.width to page.height)

            val text = page.text
            assertEquals("Hi", String(IntArray(text.size, text::codePoint), 0, 2))
            assertTrue(text.isUpright(0))
            assertEquals(listOf(30f, 50f, 12f), listOf(text.left(0), text.baseline(0), text.fontSize(0)))
            assertTrue(text.left(1) > text.left(0))
            assertEquals("Helvetica-Oblique" to true, text.font(0)?.let { it.name to it.isItalic })

            assertEquals(listOf(PdfArea(30f, 80f, 50f, 90f)), page.pictures)
            val picture = assertNotNull(pdf.picture(0, 0, maxSide = 100))
            assertEquals(2 to 1, picture.width to picture.height)
            assertEquals(listOf(0xFFFF0000.toInt(), 0xFF0000FF.toInt()), picture.argb.toList())

            val link = page.links.single()
            assertEquals(listOf(PdfArea(30f, 40f, 60f, 55f)), link.areas)
            val target = (link.destination as PdfLinkDestination.InDocument).target
            assertEquals(1, target.pageIndex)
            assertEquals(100f, assertNotNull(pdf.page(1)).space.topOf(target))

            val chapter = pdf.outline().single()
            assertEquals("Chapter é", chapter.title)
            assertEquals(1, chapter.target?.pageIndex)
            assertNull(pdf.page(2))
        }
    }
}

/**
 * Two pages whose corner isn't at 0, 0. The first is shown a quarter turn clockwise, so its text and its picture of a
 * red and a blue pixel are drawn a quarter turn back, as files with sideways pages have them.
 */
private fun turnedPdf(): ByteArray {
    val content = "BT /F1 12 Tf 0 1 -1 0 60 50 Tm (Hi) Tj ET q 0 20 -10 0 100 50 cm /I1 Do Q"
    val box = "/MediaBox [10 20 210 320]"
    val objects = listOf(
        "<< /Type /Catalog /Pages 2 0 R /Outlines 8 0 R >>",
        "<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >>",
        "<< /Type /Page /Parent 2 0 R $box /Rotate 90 /Contents 5 0 R /Annots [10 0 R] " +
            "/Resources << /Font << /F1 6 0 R >> /XObject << /I1 7 0 R >> >> >>",
        "<< /Type /Page /Parent 2 0 R $box >>",
        "<< /Length ${content.length} >>\nstream\n$content\nendstream",
        "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Oblique >>",
        "<< /Type /XObject /Subtype /Image /Width 2 /Height 1 /BitsPerComponent 8 /ColorSpace /DeviceRGB " +
            "/Filter /ASCIIHexDecode /Length 13 >>\nstream\nFF00000000FF>\nendstream",
        "<< /Type /Outlines /First 9 0 R /Last 9 0 R /Count 1 >>",
        "<< /Title <FEFF00430068006100700074006500720020 00E9> /Parent 8 0 R /Dest [4 0 R /XYZ null 220 null] >>",
        "<< /Type /Annot /Subtype /Link /Rect [50 50 65 80] /Dest [4 0 R /XYZ null 220 null] >>",
    )
    val file = StringBuilder("%PDF-1.4\n")
    val offsets = objects.mapIndexed { index, body ->
        file.length.also { file.append("${index + 1} 0 obj\n$body\nendobj\n") }
    }
    val table = file.length
    file.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
    offsets.forEach { file.append("${it.toString().padStart(10, '0')} 00000 n \n") }
    file.append("trailer << /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$table\n%%EOF\n")
    return file.toString().toByteArray(Charsets.ISO_8859_1)
}
