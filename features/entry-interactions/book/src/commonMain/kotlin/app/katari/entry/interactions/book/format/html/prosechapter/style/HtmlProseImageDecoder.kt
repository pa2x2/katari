package app.katari.entry.interactions.book.format.html.prosechapter.style

import app.katari.entry.interactions.book.document.model.BookDocumentAlignment
import app.katari.entry.interactions.book.document.model.BookDocumentImageLength
import app.katari.entry.interactions.book.document.model.BookDocumentImageSize
import app.katari.entry.interactions.book.document.model.MAX_IMAGE_DP
import app.katari.entry.interactions.book.document.model.MAX_IMAGE_EM
import app.katari.entry.interactions.book.document.model.MIN_IMAGE_DP
import app.katari.entry.interactions.book.document.model.MIN_IMAGE_EM
import app.katari.entry.interactions.book.document.model.MIN_IMAGE_FRACTION
import app.katari.entry.interactions.book.format.html.prosechapter.css.CssLength
import app.katari.entry.interactions.book.format.html.prosechapter.css.parseCssLength
import org.jsoup.nodes.Element

/** The size [this] picture declares. One that [floats] fills its slot beside the text, which has its width. */
internal fun Element.imageSize(floats: Boolean): BookDocumentImageSize {
    val width = imageLength("width")
    return BookDocumentImageSize(
        width = if (floats && width != null) BookDocumentImageLength.Fraction(1f) else width,
        height = imageLength("height").takeUnless { it is BookDocumentImageLength.Fraction },
        maxWidth = imageLength("max-width").takeUnless { floats },
        maxHeight = imageLength("max-height").takeUnless { it is BookDocumentImageLength.Fraction },
    )
}

/** Where side margins set to `auto` put [this] picture in its row, or null where its paragraph decides. */
internal fun Element.imagePosition(): BookDocumentAlignment? {
    if (documentStyle("margin-left") != "auto") return null
    return if (documentStyle("margin-right") == "auto") BookDocumentAlignment.CENTER else BookDocumentAlignment.END
}

private fun Element.imageLength(property: String): BookDocumentImageLength? =
    when (val length = parseCssLength(documentStyle(property))) {
        null -> null
        is CssLength.Px ->
            length.value.takeIf { it > 0f }?.let {
                BookDocumentImageLength.Dp(it.coerceIn(MIN_IMAGE_DP, MAX_IMAGE_DP))
            }
        is CssLength.Em ->
            length.value.takeIf { it > 0f }?.let {
                BookDocumentImageLength.Em(it.coerceIn(MIN_IMAGE_EM, MAX_IMAGE_EM))
            }
        is CssLength.Percent ->
            length.value.takeIf { it > 0f }?.let {
                BookDocumentImageLength.Fraction((it / 100f).coerceIn(MIN_IMAGE_FRACTION, 1f))
            }
    }
