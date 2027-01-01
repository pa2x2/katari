package eu.kanade.tachiyomi.ui.entry.cover

import app.katari.core.common.platform.PlatformFacility
import okio.Source
import tachiyomi.domain.storage.DocumentUri

/** The image the user picked as an entry's new cover. */
@PlatformFacility
interface EntryCoverDocuments {
    /** Null when [document] can't be opened. */
    fun open(document: DocumentUri): Source?
}
