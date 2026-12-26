package app.katari.core.pdf.page

import app.katari.core.pdf.outline.PdfTarget
import app.katari.core.pdf.outline.readTarget
import app.katari.core.pdf.pdfium.PdfiumNative

/** A link over [areas], one for each line of text it covers. */
data class PdfLink(val areas: List<PdfArea>, val destination: PdfLinkDestination)

sealed interface PdfLinkDestination {
    data class InDocument(val target: PdfTarget) : PdfLinkDestination

    /** [address] as the file has it, which may not be a valid one. */
    data class Web(val address: String) : PdfLinkDestination
}

/** The page's links, without those that do something else, such as run a script. */
internal fun PdfiumNative.readLinks(document: Long, page: Long, space: PdfPageSpace): List<PdfLink> =
    links(page).toList().mapNotNull { link ->
        val destination = readTarget(document, linkDestination(document, link))?.let(PdfLinkDestination::InDocument)
            ?: linkAddress(document, link)?.decodeToString()?.let(PdfLinkDestination::Web)
            ?: return@mapNotNull null
        PdfLink(space.areas(linkAreas(link)), destination)
    }
