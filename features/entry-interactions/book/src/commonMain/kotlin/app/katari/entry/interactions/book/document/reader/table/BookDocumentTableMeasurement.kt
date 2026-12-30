package app.katari.entry.interactions.book.document.reader.table

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentTableLayout
import app.katari.entry.interactions.book.document.reader.BOOK_DOCUMENT_BASE_TEXT_SIZE_SP
import app.katari.entry.interactions.book.document.reader.BookDocumentTypography
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentTypography
import app.katari.entry.interactions.book.document.reader.rememberBookDocumentFonts
import app.katari.entry.interactions.book.document.reader.theme.LocalBookDocumentAuthoredStyling
import kotlin.math.roundToInt

/** What the geometry of a table depends on besides the table, its fonts and its width. */
internal data class BookDocumentTableEnvironment(
    val density: Density,
    val localeList: LocaleList,
    val fontFamilyResolver: FontFamily.Resolver,
    val typography: BookDocumentTypography,
    val publisherStyles: Boolean,
)

@Composable
internal fun rememberBookDocumentTableEnvironment(): BookDocumentTableEnvironment {
    val density = LocalDensity.current
    val localeList = LocalLocaleList.current
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val typography = LocalBookDocumentTypography.current.forTables()
    val publisherStyles = LocalBookDocumentAuthoredStyling.current.enabled
    return remember(density, localeList, fontFamilyResolver, typography, publisherStyles) {
        BookDocumentTableEnvironment(density, localeList, fontFamilyResolver, typography, publisherStyles)
    }
}

/** Lays out [block], the table [grid] arranges, in [width] pixels. */
internal fun BookDocumentTableEnvironment.measure(
    block: BookDocumentBlock,
    grid: BookDocumentTableLayout,
    fonts: Map<String, FontFamily>,
    width: Int,
): BookDocumentTableGeometry {
    val table = block.content as BookDocumentBlockContent.Table
    val emPx = with(density) { (BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * typography.textScale).dp.toPx() }
    val specs = grid.rows.flatMap { it.placements }.map { (_, cell) ->
        val wishes = listOfNotNull(cell.box.widthFraction?.times(width), cell.box.maxWidthEm?.times(emPx))
        BookDocumentTableCellSpec(
            text = bookDocumentTableCellText(cell, block, fonts, typography),
            frame = table.cellFrame(cell, publisherStyles, typography.textScale).toPx(density),
            width = wishes.minOrNull()?.takeIf { publisherStyles }?.roundToInt(),
        )
    }
    return measureBookDocumentTable(
        grid,
        specs,
        BookDocumentTableTextMeasurer(density, localeList, fontFamilyResolver),
        width,
        fillsWidth = publisherStyles && table.fillsWidth,
    )
}

/** Resolves cell typography and invalidates geometry when reading width or fonts change. */
@Composable
internal fun rememberBookDocumentTableGeometry(
    grid: BookDocumentTableLayout,
    block: BookDocumentBlock,
    viewportWidth: Dp,
): BookDocumentTableGeometry {
    val environment = rememberBookDocumentTableEnvironment()
    val fonts = rememberBookDocumentFonts(block)
    val width = with(environment.density) { viewportWidth.roundToPx().coerceAtLeast(1) }
    val cache = LocalBookDocumentTableCache.current
    cache?.get(block, width, fonts)?.let { return it }
    return remember(environment, grid, block, fonts, width) { environment.measure(block, grid, fonts, width) }
}
