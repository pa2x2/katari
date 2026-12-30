package app.katari.core.pdf.pdfium

/**
 * PDFium's functions, one call to each. PDFium isn't thread safe, not even between documents, so every call is made
 * within [pdfium]. A handle is 0 where there is nothing to point to, and coordinates are the page's own, which
 * [app.katari.core.pdf.page.PdfPageSpace] turns into places on the page as shown.
 */
internal object PdfiumNative {
    init {
        loadPdfiumLibrary()
        initialize()
    }

    @JvmStatic
    private external fun initialize()

    @JvmStatic
    external fun openDocument(path: ByteArray): Long

    /** The file behind a descriptor, which stays the caller's to close; 0 when it can't be read at any place. */
    @JvmStatic
    external fun openDescriptor(descriptor: Int): Long

    /** Only after the document in it is closed. */
    @JvmStatic
    external fun closeDescriptor(file: Long)

    /** The document in a [file] of [openDescriptor]. */
    @JvmStatic
    external fun openDocumentIn(file: Long): Long

    /** Why the last opening of a document failed, one of PDFium's `FPDF_ERR_` numbers. */
    @JvmStatic
    external fun lastError(): Int

    @JvmStatic
    external fun closeDocument(document: Long)

    @JvmStatic
    external fun pageCount(document: Long): Int

    @JvmStatic
    external fun language(document: Long): String?

    /** What the file says about itself under [name], such as `Title`. */
    @JvmStatic
    external fun information(document: Long, name: ByteArray): String?

    /** [parent] is 0 for the top of the contents list. */
    @JvmStatic
    external fun firstBookmark(document: Long, parent: Long): Long

    @JvmStatic
    external fun nextBookmark(document: Long, bookmark: Long): Long

    @JvmStatic
    external fun bookmarkTitle(bookmark: Long): String?

    @JvmStatic
    external fun bookmarkDestination(document: Long, bookmark: Long): Long

    /** The index of the page, or a negative number without one. */
    @JvmStatic
    external fun destinationPage(document: Long, destination: Long): Int

    /** x and y, each NaN when the destination leaves it open. */
    @JvmStatic
    external fun destinationPoint(destination: Long): FloatArray

    /** The width and height a page is shown with, without loading it; null when it can't be read. */
    @JvmStatic
    external fun pageSize(document: Long, index: Int): FloatArray?

    /** Reads the page's text and pictures too. */
    @JvmStatic
    external fun openPage(document: Long, index: Int): Long

    @JvmStatic
    external fun closePage(page: Long)

    /** Left, bottom, right and top of the part of the page that is shown. */
    @JvmStatic
    external fun pageBox(page: Long): FloatArray

    /** The quarter turns clockwise the page is shown with. */
    @JvmStatic
    external fun pageRotation(page: Long): Int

    /** Code points, U+FFFD for a character whose font doesn't say what it stands for. */
    @JvmStatic
    external fun characters(page: Long): IntArray

    /**
     * [CHARACTER_PLACE_SIZE] numbers for each character: the x and y of its origin; left, bottom, right and top of its
     * box; its size; and the x and y of the direction it is written in.
     */
    @JvmStatic
    external fun characterPlaces(page: Long): FloatArray

    /** The font of each character, 0 for the spaces and line ends PDFium puts between words. */
    @JvmStatic
    external fun characterFonts(page: Long): LongArray

    @JvmStatic
    external fun fontName(font: Long): ByteArray?

    @JvmStatic
    external fun fontWeight(font: Long): Int

    /** The flags of the PDF specification's font descriptors. */
    @JvmStatic
    external fun fontFlags(font: Long): Int

    /** How far the font moves on after [character] at a size of 1000, or 0 when it lacks it. */
    @JvmStatic
    external fun fontAdvance(font: Long, character: Int): Float

    @JvmStatic
    external fun links(page: Long): LongArray

    /** Left, bottom, right and top of each area. */
    @JvmStatic
    external fun linkAreas(link: Long): FloatArray

    @JvmStatic
    external fun linkDestination(document: Long, link: Long): Long

    @JvmStatic
    external fun linkAddress(document: Long, link: Long): ByteArray?

    /** Left, bottom, right and top of each picture. */
    @JvmStatic
    external fun pictureBoxes(page: Long): FloatArray

    /** Changes the page's picture, so the [page] can't be read afterwards. */
    @JvmStatic
    external fun renderPicture(document: Long, page: Long, index: Int, maxSide: Int): Long

    /** Draws the page over the pixels of [argb], stretched to fill them; false when it can't. */
    @JvmStatic
    external fun drawPage(
        document: Long,
        index: Int,
        argb: IntArray,
        width: Int,
        height: Int,
        annotations: Boolean,
    ): Boolean

    @JvmStatic
    external fun destroyPicture(picture: Long)

    @JvmStatic
    external fun pictureWidth(picture: Long): Int

    @JvmStatic
    external fun pictureHeight(picture: Long): Int

    @JvmStatic
    external fun picturePixels(picture: Long): IntArray

    const val CHARACTER_PLACE_SIZE = 9
}

internal inline fun <T> pdfium(block: PdfiumNative.() -> T): T = synchronized(PdfiumNative) { PdfiumNative.block() }
