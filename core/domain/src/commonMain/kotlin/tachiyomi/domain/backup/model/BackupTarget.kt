package tachiyomi.domain.backup.model

import tachiyomi.domain.storage.DocumentUri

/** Where a backup the person starts goes. */
sealed interface BackupTarget {
    /** The document a file picker gave. */
    data class Document(val uri: DocumentUri) : BackupTarget

    /** A backup destination, by its id. */
    data class Destination(val id: String) : BackupTarget
}
