package app.katari.entry.interactions.book.format.pdf.resource

import app.katari.core.image.encode.writeLossless
import app.katari.core.image.encode.writeLossy
import app.katari.core.pdf.PdfDocument
import app.katari.core.pdf.page.PdfPictureImage
import app.katari.entry.interactions.book.content.sniffBookResourceMediaType
import app.katari.entry.interactions.book.preparation.BookPublicationResource
import app.katari.entry.interactions.book.preparation.BookPublicationResourceLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Draws the pictures of an open PDF when the reader shows them. */
internal class PdfPictureLoader(private val document: PdfDocument) : BookPublicationResourceLoader {
    override suspend fun load(
        resourceId: String,
        acceptedMediaTypes: Set<String>,
        maxBytes: Int,
    ): Result<BookPublicationResource> = try {
        val id = requireNotNull(PdfPictureId.parse(resourceId)) { "The PDF has no resource $resourceId" }
        val bytes = withContext(Dispatchers.IO) {
            val picture = requireNotNull(document.picture(id.pageIndex, id.pictureIndex, MAX_SIDE)) {
                "The picture can't be drawn"
            }
            picture.encoded()
        }
        val mediaType = sniffBookResourceMediaType(bytes)
        require(mediaType in acceptedMediaTypes) { "The PDF's pictures aren't accepted as $mediaType" }
        require(bytes.size <= maxBytes) { "The picture exceeds its byte limit" }
        Result.success(BookPublicationResource(resourceId, mediaType, bytes))
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        Result.failure(error)
    }

    private fun PdfPictureImage.encoded(): ByteArray = ByteArrayOutputStream().also { output ->
        if (argb.all { it ushr 24 == 0xFF }) {
            writeLossy(width, height, argb, QUALITY, output)
        } else {
            writeLossless(width, height, argb, output)
        }
    }.toByteArray()

    private companion object {
        /** In pixels, enough to look closer on a large screen. */
        const val MAX_SIDE = 2_560
        const val QUALITY = 90
    }
}
