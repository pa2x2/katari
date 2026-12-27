package app.katari.entry.interactions.book.format.pdf

import java.io.File

/** [y] is how far above the bottom of the page the text stands. */
internal data class PdfFixtureText(val x: Int, val y: Int, val size: Int, val text: String)

/** Writes a PDF of 400 by 600 points with [pages], and a contents list of titles with the page each leads to. */
internal fun File.writePdf(pages: List<List<PdfFixtureText>>, contents: Map<String, Int>) {
    val firstPage = 4
    val firstEntry = firstPage + pages.size * 2
    val outline = firstEntry + contents.size
    val objects = buildList {
        add("<< /Type /Catalog /Pages 2 0 R /Outlines $outline 0 R >>")
        add(
            "<< /Type /Pages /Kids [${pages.indices.joinToString(" ") {
                "${firstPage + it * 2} 0 R"
            }}] /Count ${pages.size} >>",
        )
        add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>")
        pages.forEachIndexed { index, texts ->
            val content = texts.joinToString("\n") { "BT /F1 ${it.size} Tf ${it.x} ${it.y} Td (${it.text}) Tj ET" }
            add(
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 400 600] /Contents ${firstPage + index * 2 + 1} 0 R " +
                    "/Resources << /Font << /F1 3 0 R >> >> >>",
            )
            add("<< /Length ${content.length} >>\nstream\n$content\nendstream")
        }
        contents.entries.forEachIndexed { index, (title, page) ->
            val next = if (index < contents.size - 1) "/Next ${firstEntry + index + 1} 0 R " else ""
            add("<< /Title ($title) /Parent $outline 0 R $next/Dest [${firstPage + page * 2} 0 R /Fit] >>")
        }
        add("<< /Type /Outlines /First $firstEntry 0 R /Last ${outline - 1} 0 R /Count ${contents.size} >>")
    }
    val file = StringBuilder("%PDF-1.4\n")
    val offsets = objects.mapIndexed { index, body ->
        file.length.also { file.append("${index + 1} 0 obj\n$body\nendobj\n") }
    }
    val table = file.length
    file.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
    offsets.forEach { file.append("${it.toString().padStart(10, '0')} 00000 n \n") }
    file.append("trailer << /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$table\n%%EOF\n")
    writeText(file.toString(), Charsets.ISO_8859_1)
}
