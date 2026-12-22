package app.katari.entry.interactions.download

import dev.icerock.moko.resources.StringResource

/** Why a download failed. The app words it, so a source's error reads the same here as anywhere else it shows. */
sealed interface EntryDownloadFailure {
    /** A problem the downloader recognised. */
    data class Known(val reason: StringResource) : EntryDownloadFailure

    /** What the source [sourceId], or downloading what it gave, raised. */
    data class Raised(val error: Throwable, val sourceId: Long) : EntryDownloadFailure
}
