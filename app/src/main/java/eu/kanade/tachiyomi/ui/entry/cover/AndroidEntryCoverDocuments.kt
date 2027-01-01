package eu.kanade.tachiyomi.ui.entry.cover

import android.app.Application
import androidx.core.net.toUri
import dev.zacsweers.metro.Inject
import okio.Source
import okio.source
import tachiyomi.domain.storage.DocumentUri

/** Reads the picked image through the content resolver. */
@Inject
class AndroidEntryCoverDocuments(private val application: Application) : EntryCoverDocuments {
    override fun open(document: DocumentUri): Source? =
        application.contentResolver.openInputStream(document.value.toUri())?.source()
}
