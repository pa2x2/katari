package app.katari.entry.interactions.book.format.pdf.page

import app.katari.core.pdf.page.PdfFont
import app.katari.core.pdf.page.PdfLinkDestination

internal data class PdfTextStyle(
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isMonospaced: Boolean = false,
    val shift: PdfTextShift = PdfTextShift.NONE,
    val link: PdfLinkDestination? = null,
)

/** Where small text stands beside the line it belongs to, as a note's number or an index in a formula does. */
internal enum class PdfTextShift { NONE, RAISED, LOWERED }

/** Many files say nothing about a font but its name, such as `CMBX10` for TeX's bold. */
internal fun PdfFont.textStyle(): PdfTextStyle {
    val name = name.substringAfter('+')
    return PdfTextStyle(
        isBold = weight >= SEMIBOLD_WEIGHT || BOLD_NAME.containsMatchIn(name),
        isItalic = isItalic || ITALIC_NAME.containsMatchIn(name),
        isMonospaced = isMonospaced,
    )
}

private const val SEMIBOLD_WEIGHT = 600
private const val TEX_FAMILY = "^(cm|sf|ec|lm)"
private val BOLD_NAME = Regex("bold|black|heavy|medi(ital)?$|${TEX_FAMILY}(ss)?bx", RegexOption.IGNORE_CASE)
private val ITALIC_NAME = Regex("ital|oblique|${TEX_FAMILY}(bx)?(ti|sl)", RegexOption.IGNORE_CASE)
