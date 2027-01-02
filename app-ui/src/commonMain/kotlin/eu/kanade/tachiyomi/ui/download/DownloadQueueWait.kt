package eu.kanade.tachiyomi.ui.download

import app.katari.entry.interactions.download.EntryDownloadWait
import app.katari.platform.presentation.platformPresentation
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/** Says what queued downloads wait for, the same on their rows, on what opens the queue and in the notification. */
val EntryDownloadWait.label: StringResource
    get() = when (this) {
        EntryDownloadWait.StorageGone, EntryDownloadWait.StorageReadOnly -> MR.strings.waiting_for_storage
        EntryDownloadWait.Network -> MR.strings.waiting_for_network
        EntryDownloadWait.Wifi -> platformPresentation.network.waitsForUnmeteredLabel
    }
