package app.katari.entry.interactions.book.document.reader

import app.katari.entry.interactions.book.document.model.BookDocumentPublicationModel
import app.katari.entry.interactions.book.document.reader.settings.BookDocumentReaderSettingsProvider
import app.katari.entry.interactions.book.processor.BookReaderProcessor
import app.katari.entry.interactions.book.publication.BookPublicationModel
import app.katari.entry.interactions.book.publication.BookPublicationModelDescriptor
import app.katari.entry.viewer.settings.shared.StandardReaderCapabilities
import app.katari.entry.viewer.settings.shared.StandardReaderSharedSettingIds

/** Built-in native reader for semantic BOOK documents. */
internal class BookDocumentReaderProcessor : BookReaderProcessor {
    override val id = PROCESSOR_ID
    override val displayName = "Document reader"
    override val viewerSettingsSurfaceId = SETTINGS_SURFACE_ID
    override val potentialReaderCapabilities = CAPABILITIES

    // Most books come chapter by chapter from online sources, where every chapter waits on the network when it
    // opens; a prepared text chapter costs little.
    override val sharedSettingsOnByDefault = setOf(StandardReaderSharedSettingIds.NextChapterPreparation)

    override fun supports(model: BookPublicationModelDescriptor): Boolean =
        model == BookDocumentPublicationModel.DESCRIPTOR

    override fun readerCapabilities(model: BookPublicationModel) =
        CAPABILITIES.takeIf { model is BookDocumentPublicationModel }.orEmpty()

    companion object {
        const val PROCESSOR_ID = "builtin.book.document"
        const val SETTINGS_SURFACE_ID = BookDocumentReaderSettingsProvider.PROVIDER_ID

        internal val CAPABILITIES = setOf(
            StandardReaderCapabilities.StableTextSelection,
            StandardReaderCapabilities.SelectionAnchoring,
            StandardReaderCapabilities.NextChapterPreparation,
            StandardReaderCapabilities.EInkRefresh,
        )
    }
}
