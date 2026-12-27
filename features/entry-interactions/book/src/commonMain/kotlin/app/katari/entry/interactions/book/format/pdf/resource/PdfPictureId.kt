package app.katari.entry.interactions.book.format.pdf.resource

/** Names a picture by where the file has it, so nothing of it has to be kept for a book that is opened again. */
internal data class PdfPictureId(val pageIndex: Int, val pictureIndex: Int) {
    override fun toString(): String = "$PREFIX$pageIndex-$pictureIndex"

    companion object {
        private const val PREFIX = "picture-"

        fun parse(resourceId: String): PdfPictureId? {
            val numbers = resourceId.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?.split('-') ?: return null
            return PdfPictureId(
                pageIndex = numbers.first().toIntOrNull() ?: return null,
                pictureIndex = numbers.getOrNull(1)?.toIntOrNull() ?: return null,
            )
        }
    }
}
